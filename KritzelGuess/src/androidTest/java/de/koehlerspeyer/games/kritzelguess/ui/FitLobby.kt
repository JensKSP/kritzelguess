/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui

import androidx.compose.runtime.Composable
import de.koehlerspeyer.games.kritzelguess.game.GameFormat
import de.koehlerspeyer.games.kritzelguess.game.GameMode
import de.koehlerspeyer.games.kritzelguess.game.multiplayer.MultiplayerSettings
import de.koehlerspeyer.games.kritzelguess.game.multiplayer.MultiplayerUiState
import de.koehlerspeyer.games.kritzelguess.multiplayer.DiscoveredLobby
import de.koehlerspeyer.games.kritzelguess.multiplayer.LobbyPlayer
import de.koehlerspeyer.games.kritzelguess.multiplayer.LobbyRole
import de.koehlerspeyer.games.kritzelguess.multiplayer.MultiplayerLobbyState
import de.koehlerspeyer.games.kritzelguess.multiplayer.PlayerSymbol

// Wide letters at the longest name a player can enter.
private const val LONG_NAME = "Wwwwwwww Mmmmmmm"
private val ROSTER =
    listOf(PlayerSymbol.STAG, PlayerSymbol.TREE, PlayerSymbol.PRETZEL, PlayerSymbol.MAYPOLE).mapIndexed { seat, symbol
        ->
        LobbyPlayer(id = "player$seat", name = LONG_NAME, symbol = symbol)
    }
// The widest rule pills: two-digit rounds and a fractional time.
private val POINTS = MultiplayerSettings(mode = GameMode.MEDIUM, rounds = 12, timePercent = 75)
private val SURVIVAL = MultiplayerSettings(format = GameFormat.ALL_YOU_CAN_DRAW, mode = GameMode.DIFFICULT)

/** The lobby before anyone joined, with [found] lobbies nearby. */
@Composable
internal fun FitSoloLobby(found: Int = 0) {
    val lobbies = ROSTER.take(found).map { DiscoveredLobby(id = it.id, name = it.name, symbol = it.symbol) }
    FitLobby(
        MultiplayerLobbyState(
            selfId = "self",
            role = LobbyRole.ALONE,
            nickname = LONG_NAME,
            symbol = PlayerSymbol.EDELWEISS,
            lobbies = lobbies,
        ),
    )
}

/** A full lobby whose guests all have [guests] as their status, seen by the host or by the last guest. */
@Composable
internal fun FitGroupLobby(
    role: LobbyRole,
    guests: SeatStatus,
    format: GameFormat = GameFormat.POINTS_CHALLENGE,
    settings: MultiplayerSettings = if (format == GameFormat.ALL_YOU_CAN_DRAW) SURVIVAL else POINTS,
) {
    val guestIds = ROSTER.drop(1).map { it.id }.toSet()
    FitLobby(
        lobby =
            MultiplayerLobbyState(
                selfId = if (role == LobbyRole.HOST) ROSTER.first().id else ROSTER.last().id,
                role = role,
                nickname = LONG_NAME,
                joinedLobbyName = LONG_NAME,
                hostId = ROSTER.first().id,
                players = ROSTER.map { it.copy(isConnected = it.id !in guestIds || guests != SeatStatus.OFFLINE) },
            ),
        state =
            MultiplayerUiState(
                settings = settings,
                ready = guestIds.takeIf { guests == SeatStatus.READY }.orEmpty(),
                incompatible = guestIds.takeIf { guests == SeatStatus.INCOMPATIBLE }.orEmpty(),
            ),
    )
}

@Composable
private fun FitLobby(lobby: MultiplayerLobbyState, state: MultiplayerUiState = MultiplayerUiState()) {
    MultiplayerLobbyScreen(
        lobby = lobby,
        state = state,
        actions =
            MultiplayerLobbyActions(
                join = {},
                cancelJoin = {},
                kick = {},
                ready = {},
                start = {},
                settings = {},
                leave = {},
            ),
    )
}
