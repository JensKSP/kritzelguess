/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.multiplayer

import android.annotation.SuppressLint
import com.google.android.gms.nearby.connection.ConnectionInfo
import com.google.android.gms.nearby.connection.ConnectionLifecycleCallback
import com.google.android.gms.nearby.connection.ConnectionResolution
import com.google.android.gms.nearby.connection.Payload
import com.google.android.gms.nearby.connection.PayloadCallback
import com.google.android.gms.nearby.connection.PayloadTransferUpdate
import de.koehlerspeyer.games.kritzelguess.R
import kotlinx.coroutines.launch

internal data class PendingConnection(
    val identity: EndpointIdentity,
    val isIncoming: Boolean,
    val token: ByteArray,
    val startedAt: Long,
    val isResume: Boolean,
    val generation: Long,
    val nonce: ByteArray = LobbyWire.secret(),
)

/** Authentication is separate from slot admission: reconnects never wait on human confirmation. */
@SuppressLint("MissingPermission")
@Suppress(
    "TooManyFunctions",
) // Lifecycle events and bounded proof/admission guards form one authentication state machine.
internal class NearbyHandshake(private val owner: NearbyMultiplayerSession) {
    internal val pending = mutableMapOf<String, PendingConnection>()
    internal val activeGenerations = mutableMapOf<String, Long>()
    internal val awaitingDisconnect = mutableSetOf<String>()
    private var generation = 0L
    val lifecycle =
        object : ConnectionLifecycleCallback() {
            override fun onConnectionInitiated(endpointId: String, info: ConnectionInfo) {
                owner.scope.launch { initiated(endpointId, info) }
            }

            override fun onConnectionResult(endpointId: String, resolution: ConnectionResolution) {
                owner.scope.launch { connected(endpointId, resolution.status.isSuccess) }
            }

            override fun onDisconnected(endpointId: String) {
                owner.scope.launch {
                    owner.diagnostics.sdkDisconnected(
                        endpoint = endpointId,
                        isLocallyRequested = endpointId in awaitingDisconnect,
                    )
                    awaitingDisconnect.remove(endpointId)
                    owner.protocol.disconnected(endpointId)
                }
            }
        }

    @Suppress("LabeledExpression") // A stale payload callback must leave only its main-thread dispatch lambda.
    private fun payloads(endpoint: String, connection: PendingConnection): PayloadCallback =
        object : PayloadCallback() {
            override fun onPayloadReceived(endpointId: String, payload: Payload) {
                owner.scope.launch {
                    val isCurrent =
                        pending[endpoint]?.generation == connection.generation ||
                            activeGenerations[endpoint] == connection.generation
                    if (!isCurrent) return@launch
                    val bytes = payload.asBytes()
                    if (bytes != null) {
                        owner.protocol.received(endpointId, bytes)
                    } else {
                        owner.client.cancelPayload(payload.id)
                    }
                }
            }

            override fun onPayloadTransferUpdate(endpointId: String, update: PayloadTransferUpdate) {
                owner.scope.launch { owner.outbox.completed(update) }
            }
        }

    fun confirm(accept: Boolean) {
        val verification = owner.state.value.verification
        if (verification == null) {
            if (!accept && owner.state.value.role == LobbyRole.JOINING) {
                owner.target?.let { owner.client.disconnectFromEndpoint(it.endpointId) }
                owner.joinFailed(reason = R.string.mp_connection_cancelled)
            }
            return
        }
        owner.publishState(owner.state.value.copy(verification = null))
        if (accept) {
            val connection = pending[verification.endpointId] ?: return
            owner.client.acceptConnection(verification.endpointId, payloads(verification.endpointId, connection))
        } else {
            owner.client.rejectConnection(verification.endpointId)
            pending.remove(verification.endpointId)
            if (owner.state.value.role == LobbyRole.JOINING) {
                owner.joinFailed(reason = R.string.mp_connection_cancelled)
            } else owner.startRadio()
        }
    }

    fun clear() {
        pending.clear()
        activeGenerations.clear()
        awaitingDisconnect.clear()
    }

    fun cancelNewAdmissions() {
        pending
            .filterValues { !it.isResume }
            .keys
            .toList()
            .forEach { endpoint ->
                owner.client.rejectConnection(endpoint)
                owner.client.disconnectFromEndpoint(endpoint)
                pending.remove(endpoint)
            }
        owner.publishState(owner.state.value.copy(verification = null))
    }

    fun expire(now: Long) {
        pending
            .filterValues { connection ->
                now - connection.startedAt >
                    if (connection.isResume) NearbyLimits.PROOF_TIMEOUT_MS else NearbyLimits.ADMISSION_TIMEOUT_MS
            }
            .keys
            .toList()
            .forEach { endpoint ->
                owner.client.rejectConnection(endpoint)
                owner.client.disconnectFromEndpoint(endpoint)
                pending.remove(endpoint)
                if (owner.state.value.verification?.endpointId == endpoint) {
                    owner.publishState(owner.state.value.copy(verification = null))
                }
                if (owner.state.value.role == LobbyRole.JOINING) owner.joinFailed()
            }
    }

    @Suppress("ReturnCount") // Independent admission guard failures all reject before allocating a player slot.
    private fun initiated(endpoint: String, info: ConnectionInfo) {
        val identity = LobbyWire.endpoint(info.endpointInfo)
        if (identity == null || owner.state.value.role == LobbyRole.CLOSED || endpoint in awaitingDisconnect) {
            owner.client.rejectConnection(endpoint)
            return
        }
        val isIncoming = info.isIncomingConnection
        val isResume = if (isIncoming) identity.isReconnect else owner.reconnectStartedAt != null
        if (isIncoming && !allowIncoming(identity, isResume)) {
            owner.client.rejectConnection(endpoint)
            return
        }
        val expectedSession = owner.hostSessionId ?: owner.target?.sessionId
        if (!isIncoming && identity.sessionId != expectedSession) {
            owner.client.rejectConnection(endpoint)
            return
        }
        val connection =
            PendingConnection(
                identity = identity,
                isIncoming = isIncoming,
                token = info.rawAuthenticationToken,
                startedAt = owner.now(),
                isResume = isResume,
                generation = ++generation,
            )
        pending[endpoint] = connection
        // A reconnect proves itself with its secret, and a guest already chose this lobby by tapping Join.
        // Only the host decides on a new player, by name.
        if (isResume || !isIncoming) {
            owner.client.acceptConnection(endpoint, payloads(endpoint, connection))
        } else {
            owner.publishState(
                owner.state.value.copy(
                    verification = ConnectionVerification(endpointId = endpoint, name = identity.name),
                ),
            )
        }
    }

    private fun allowIncoming(identity: EndpointIdentity, isResume: Boolean): Boolean {
        if (identity.targetSessionId != owner.ownSessionId) return false
        return if (isResume) canResume(identity) else canAdmit(identity)
    }

    private fun canResume(identity: EndpointIdentity): Boolean {
        val disconnected = owner.disconnectedAt[identity.playerId]
        val isWithinWindow = disconnected == null || owner.now() - disconnected < NearbyLimits.RECONNECT_TIMEOUT_MS
        return owner.secrets.containsKey(identity.playerId) &&
            identity.playerId !in owner.revoked &&
            isWithinWindow &&
            pending.values.none { it.isResume }
    }

    private fun canAdmit(identity: EndpointIdentity): Boolean {
        val state = owner.state.value
        val isAllowed =
            LobbyAdmission.acceptsFirstJoin(
                state = state,
                ownSession = owner.ownSessionId,
                identity = identity,
                outgoingSession = owner.target?.sessionId,
                isAdmissionPaused = pending.values.any { !it.isResume } || !owner.isForeground,
            )
        if (!isAllowed) return false
        if (state.role == LobbyRole.JOINING) {
            owner.target = null
            owner.joinRequestedAt = null
            owner.publishState(state.copy(role = LobbyRole.ALONE))
        }
        return true
    }

    private fun connectionFailed(endpoint: String, connection: PendingConnection) {
        pending.remove(endpoint)
        if (owner.state.value.verification?.endpointId == endpoint) {
            owner.publishState(owner.state.value.copy(verification = null))
        }
        if (!connection.isIncoming && !connection.isResume) owner.joinFailed(reason = R.string.mp_connection_full)
    }

    private fun connected(endpoint: String, success: Boolean) {
        val connection = pending[endpoint]
        if (connection == null) {
            if (!success && owner.target?.endpointId == endpoint && owner.state.value.role == LobbyRole.JOINING) {
                owner.joinFailed(reason = R.string.mp_connection_full)
            }
            return
        }
        if (!success) {
            connectionFailed(endpoint, connection)
            return
        }
        if (connection.isIncoming) {
            if (connection.isResume) {
                owner.sendPacket(
                    endpoint,
                    LobbyWire.packet(LobbyWire.CHALLENGE) {
                        with(LobbyWire) { blob(connection.nonce) }
                    },
                )
            } else owner.protocol.admit(endpoint, connection)
        }
    }
}
