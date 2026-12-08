/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.multiplayer

import de.koehlerspeyer.games.kritzelguess.R

/** Count actual authenticated links, including spectators, rather than a guest's stale roster. */
internal fun NearbyMultiplayerSession.refreshSessionConnectivity() = publishState(state.value)

/** Roster and actual-link quorum must become visible in one atomic state emission. */
internal fun NearbyMultiplayerSession.publishState(next: MultiplayerLobbyState) {
    val connected = LobbyConnectivity.reconcile(previous = state.value, next = next, peerIds = peerEndpoints.keys)
    if (connected.isIsolated && isolatedAt == null) isolatedAt = now()
    if (!connected.isIsolated) isolatedAt = null
    mutableState.value = connected
    resumeStaleAdvertisement()
}

/** Preserve the session/result identity for the explicit loser screen until the user leaves. */
internal fun NearbyMultiplayerSession.markSessionDefeated() {
    val current = state.value
    radio.stop()
    client.stopAllEndpoints()
    peerEndpoints.clear()
    endpointPlayers.clear()
    outbox.clear()
    handshake.clear()
    secrets.clear()
    reconnectSecret = null
    reconnectStartedAt = null
    publishState(
        current.copy(
            isDefeated = true,
            notice = R.string.mp_connection_lost,
            isIsolated = true,
            isMigrating = false,
        ),
    )
    NearbySessionService.stop(context)
}
