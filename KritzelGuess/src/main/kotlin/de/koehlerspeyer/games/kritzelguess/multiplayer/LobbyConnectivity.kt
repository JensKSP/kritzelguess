/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.multiplayer

import de.koehlerspeyer.games.kritzelguess.R

/** Derive actual transport quorum together with each prospective roster, never in a later emission. */
internal object LobbyConnectivity {
    /** What a player reads when nobody returned in time. The host has no host to lose. */
    fun lossNotice(isHost: Boolean): Int =
        if (isHost) R.string.mp_connection_defeat_body else R.string.mp_connection_lost

    fun reconcile(
        previous: MultiplayerLobbyState,
        next: MultiplayerLobbyState,
        peerIds: Set<String>,
    ): MultiplayerLobbyState {
        val hasHostLink = next.hostId in peerIds
        val hasSessionLink = if (next.isHost) peerIds.any { it != next.selfId } else hasHostLink
        val isIsolated = next.isDefeated || next.isInMatch && !hasSessionLink
        val missing =
            when {
                !isIsolated -> next.players.filter { !it.isConnected }.map { it.id }.toSet()
                !next.isHost -> next.missingPlayerIds + listOfNotNull(next.hostId)
                else ->
                    next.missingPlayerIds +
                        (previous.players + next.players).filter { it.id != next.selfId }.map { it.id }
            }
        return next.copy(isIsolated = isIsolated, missingPlayerIds = missing)
    }
}
