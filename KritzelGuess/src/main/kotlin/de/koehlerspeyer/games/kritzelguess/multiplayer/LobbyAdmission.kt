/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.multiplayer

/** Pure admission policy shared by first joins and deterministic crossed-join arbitration. */
internal object LobbyAdmission {
    private const val CAPACITY = 4

    fun acceptsFirstJoin(
        state: MultiplayerLobbyState,
        ownSession: String,
        identity: EndpointIdentity,
        outgoingSession: String?,
        isAdmissionPaused: Boolean,
    ): Boolean {
        val isCapacityUnavailable = state.players.size >= CAPACITY || isAdmissionPaused
        val isInvalidIdentity =
            identity.targetSessionId != ownSession || state.players.any { it.id == identity.playerId }
        val isRejected = isInvalidIdentity || state.isInMatch || state.isMigrating || isCapacityUnavailable
        if (isRejected || state.radioIssue != null) return false
        return when (state.role) {
            LobbyRole.ALONE,
            LobbyRole.HOST -> true
            LobbyRole.JOINING -> outgoingSession == identity.sessionId && ownSession < identity.sessionId
            LobbyRole.CLOSED,
            LobbyRole.GUEST -> false
        }
    }
}
