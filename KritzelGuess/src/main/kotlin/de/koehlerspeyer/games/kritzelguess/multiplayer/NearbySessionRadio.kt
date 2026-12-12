/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.multiplayer

import android.annotation.SuppressLint
import com.google.android.gms.nearby.connection.AdvertisingOptions
import com.google.android.gms.nearby.connection.DiscoveredEndpointInfo
import com.google.android.gms.nearby.connection.DiscoveryOptions
import com.google.android.gms.nearby.connection.EndpointDiscoveryCallback
import com.google.android.gms.nearby.connection.Strategy
import de.koehlerspeyer.games.kritzelguess.R
import kotlinx.coroutines.launch

/** Keeps host advertising stable while connected, and searches only when necessary. */
@SuppressLint("MissingPermission")
internal class NearbySessionRadio(private val owner: NearbyMultiplayerSession) {
    private val radioCheck = NearbyRadioCheck()
    private var isAdvertising = false
    private var isDiscovering = false
    var generation = 0
        private set

    private val serviceId
        get() = owner.context.packageName + ".local_multiplayer.v1"

    private val discovery =
        object : EndpointDiscoveryCallback() {
            override fun onEndpointFound(endpointId: String, info: DiscoveredEndpointInfo) {
                owner.scope.launch { if (isDiscovering) found(endpointId, info) }
            }

            override fun onEndpointLost(endpointId: String) {
                owner.scope.launch {
                    owner.found.entries.removeAll { it.value.endpointId == endpointId }
                    publishFound()
                }
            }
        }

    fun start() {
        val value = owner.state.value
        val isInactive = value.role == LobbyRole.CLOSED || !value.isAvailable
        val isPaused = !owner.isForeground && value.role == LobbyRole.ALONE
        if (isInactive || isPaused) return
        if (!NearbyPermissions.granted(owner.context)) {
            if (value.radioIssue == null) owner.notice(R.string.mp_connection_permissions)
            return
        }
        // Keep established sessions and their reconnection window independent of lobby setup.
        if (value.role != LobbyRole.ALONE || isLobbyReady()) {
            advertise()
            discover()
        }
    }

    private fun isLobbyReady(): Boolean {
        val previous = owner.state.value.radioIssue
        val issue =
            radioCheck.update(
                previous = previous,
                observed = NearbyRadioIssue.check(owner.context),
                nowMs = owner.now(),
            )
        if (issue != previous) {
            if (issue != null) {
                if (isAdvertising || isDiscovering) stop()
                owner.handshake.cancelNewAdmissions()
                owner.found.clear()
            }
            owner.publishState(owner.state.value.copy(radioIssue = issue, lobbies = emptyList()))
        }
        return issue == null
    }

    fun stopDiscovery() {
        isDiscovering = false
        owner.client.stopDiscovery()
    }

    fun stopAdvertising() {
        isAdvertising = false
        owner.client.stopAdvertising()
    }

    fun stop() {
        generation++
        radioCheck.reset()
        stopDiscovery()
        stopAdvertising()
    }

    private fun advertise() {
        if (isAdvertising || owner.state.value.role !in listOf(LobbyRole.ALONE, LobbyRole.HOST)) return
        isAdvertising = true
        val expected = generation
        owner.client
            .startAdvertising(
                LobbyWire.advertisement(
                    identity =
                        EndpointIdentity(
                            sessionId = owner.ownSessionId,
                            name = owner.state.value.lobbyName,
                            playerId = owner.state.value.selfId,
                            symbol = owner.state.value.ownSymbol,
                        ),
                ),
                serviceId,
                owner.handshake.lifecycle,
                AdvertisingOptions.Builder().setStrategy(Strategy.P2P_STAR).build(),
            )
            .addOnFailureListener { failure ->
                logNearbyFailure("advertise", failure)
                if (expected == generation) {
                    isAdvertising = false
                    owner.notice(R.string.mp_connection_failed)
                }
            }
    }

    private fun discover() {
        val isDiscoveryNeeded = owner.state.value.role == LobbyRole.ALONE || owner.reconnectStartedAt != null
        if (isDiscovering || !isDiscoveryNeeded) return
        isDiscovering = true
        val expected = generation
        owner.client
            .startDiscovery(
                serviceId,
                discovery,
                DiscoveryOptions.Builder().setStrategy(Strategy.P2P_STAR).build(),
            )
            .addOnFailureListener { failure ->
                logNearbyFailure("discover", failure)
                if (expected == generation) {
                    isDiscovering = false
                    owner.notice(R.string.mp_connection_failed)
                }
            }
    }

    private fun found(endpointId: String, info: DiscoveredEndpointInfo) {
        val identity = LobbyWire.endpoint(info.endpointInfo) ?: return
        if (identity.playerId == owner.state.value.selfId) return
        val endpoint =
            FoundEndpoint(
                endpointId = endpointId,
                sessionId = identity.sessionId,
                name = identity.name,
                hostId = identity.playerId,
                symbol = identity.symbol,
            )
        owner.found[identity.sessionId] = endpoint
        if (owner.reconnectStartedAt != null && identity.sessionId == owner.hostSessionId) {
            owner.request(endpoint, true)
        }
        publishFound()
    }

    private fun publishFound() {
        owner.publishState(
            owner.state.value.copy(
                lobbies =
                    owner.found.values.map { DiscoveredLobby(id = it.sessionId, name = it.name, symbol = it.symbol) },
            ),
        )
    }
}
