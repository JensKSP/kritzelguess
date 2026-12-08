/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.multiplayer

internal enum class LobbyRole {
    CLOSED,
    ALONE,
    JOINING,
    HOST,
    GUEST,
}

internal data class LobbyPlayer(val id: String, val name: String, val isConnected: Boolean = true)

internal data class DiscoveredLobby(val id: String, val name: String)

internal data class ConnectionVerification(val endpointId: String, val name: String, val code: String)

internal data class MultiplayerMessage(val senderId: String, val payload: ByteArray)

internal data class MultiplayerLobbyState(
    val selfId: String,
    val role: LobbyRole = LobbyRole.CLOSED,
    val lobbyName: String = "",
    val nickname: String = "",
    val hostId: String? = null,
    val players: List<LobbyPlayer> = emptyList(),
    val lobbies: List<DiscoveredLobby> = emptyList(),
    val verification: ConnectionVerification? = null,
    val notice: Int? = null,
    val isInMatch: Boolean = false,
    val isAvailable: Boolean = true,
    val hostEpoch: Long = 0,
    val isMigrating: Boolean = false,
    val isIsolated: Boolean = false,
    val isDefeated: Boolean = false,
    val missingPlayerIds: Set<String> = emptySet(),
) {
    val isHost
        get() = role == LobbyRole.HOST

    val isJoinAllowed
        get() = role == LobbyRole.ALONE && verification == null
}
