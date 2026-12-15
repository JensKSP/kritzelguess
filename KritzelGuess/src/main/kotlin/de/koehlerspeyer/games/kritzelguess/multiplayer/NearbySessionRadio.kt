/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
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
    private var discovery: Search? = null
    var generation = 0
        private set

    private val serviceId
        get() = owner.context.packageName + ".local_multiplayer.v1"

    // Nearby can deliver callbacks after stopDiscovery, including during the next search.
    private inner class Search : EndpointDiscoveryCallback() {
        private val isCurrent
            get() = discovery === this

        override fun onEndpointFound(endpointId: String, info: DiscoveredEndpointInfo) {
            owner.scope.launch { if (isCurrent) found(endpointId, info) }
        }

        override fun onEndpointLost(endpointId: String) {
            owner.scope.launch {
                if (isCurrent) {
                    owner.found.lost(endpointId)
                    publishFound()
                }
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
                if (isAdvertising || discovery != null) stop()
                owner.handshake.cancelNewAdmissions()
                owner.found.clear()
            }
            owner.publishState(owner.state.value.copy(radioIssue = issue, lobbies = emptyList()))
        }
        return issue == null
    }

    fun stopDiscovery() {
        discovery = null
        owner.client.stopDiscovery()
        clearResults()
    }

    private fun clearResults() {
        // Only a guest needs its last known host endpoint for immediate reconnect.
        val state = owner.state.value
        owner.found.clear(owner.hostSessionId.takeIf { state.role == LobbyRole.GUEST })
        if (state.lobbies.isNotEmpty()) owner.publishState(state.copy(lobbies = emptyList()))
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
        if (discovery != null || !isDiscoveryNeeded) return
        val search = Search()
        discovery = search
        owner.client
            .startDiscovery(
                serviceId,
                search,
                DiscoveryOptions.Builder().setStrategy(Strategy.P2P_STAR).build(),
            )
            .addOnFailureListener { failure ->
                logNearbyFailure("discover", failure)
                if (discovery === search) {
                    discovery = null
                    clearResults()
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
        owner.found.record(endpoint)
        if (owner.reconnectStartedAt != null && identity.sessionId == owner.hostSessionId) {
            owner.request(endpoint, true)
        }
        publishFound()
    }

    private fun publishFound() {
        val state = owner.state.value
        if (state.role == LobbyRole.ALONE || state.role == LobbyRole.JOINING) {
            owner.publishState(state.copy(lobbies = owner.found.lobbies()))
        }
    }
}
