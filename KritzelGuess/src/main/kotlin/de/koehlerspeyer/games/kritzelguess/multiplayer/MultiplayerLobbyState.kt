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

internal data class LobbyPlayer(
    val id: String,
    val name: String,
    val isConnected: Boolean = true,
    val symbol: PlayerSymbol = PlayerSymbol.HAT,
)

internal data class DiscoveredLobby(val id: String, val name: String, val symbol: PlayerSymbol = PlayerSymbol.HAT)

/** A new player asks the host to join; the host lets them in or declines. */
internal data class ConnectionVerification(val endpointId: String, val name: String)

internal data class MultiplayerMessage(val senderId: String, val payload: ByteArray)

internal data class MultiplayerLobbyState(
    val selfId: String,
    val role: LobbyRole = LobbyRole.CLOSED,
    val nickname: String = "",
    /** The symbol this player chose; in a lobby the roster has the one they actually wear. */
    val symbol: PlayerSymbol = PlayerSymbol.HAT,
    /** The name the host announced when this device joined as a guest. */
    val joinedLobbyName: String = "",
    val hostId: String? = null,
    val players: List<LobbyPlayer> = emptyList(),
    val lobbies: List<DiscoveredLobby> = emptyList(),
    val verification: ConnectionVerification? = null,
    val notice: Int? = null,
    val isInMatch: Boolean = false,
    val isAvailable: Boolean = true,
    val radioIssue: NearbyRadioIssue? = null,
    val hostEpoch: Long = 0,
    val isMigrating: Boolean = false,
    val isIsolated: Boolean = false,
    val isDefeated: Boolean = false,
    val missingPlayerIds: Set<String> = emptySet(),
) {
    val isHost
        get() = role == LobbyRole.HOST

    val isJoinAllowed
        get() = role == LobbyRole.ALONE && verification == null && radioIssue == null

    /** A lobby carries its host's name; players see it as "Mia’s lobby" and the code tells lobbies apart by ID. */
    val lobbyName
        get() = if (role == LobbyRole.GUEST) joinedLobbyName else nickname

    /** The host may have handed out another symbol when this player's choice was already taken. */
    val ownSymbol
        get() = players.firstOrNull { it.id == selfId }?.symbol ?: symbol

    /** Symbols other players in this lobby wear, so nobody can pick them. */
    val takenSymbols
        get() = players.filterNot { it.id == selfId }.associate { it.symbol to it.name }
}
