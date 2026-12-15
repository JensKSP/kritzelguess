/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.HourglassEmpty
import androidx.compose.material.icons.rounded.LinkOff
import androidx.compose.material.icons.rounded.SyncProblem
import androidx.compose.material.icons.rounded.TextFields
import androidx.compose.material.icons.rounded.TimerOff
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import de.koehlerspeyer.games.kritzelguess.R
import de.koehlerspeyer.games.kritzelguess.game.multiplayer.MultiplayerMatchPlayer
import de.koehlerspeyer.games.kritzelguess.game.multiplayer.MultiplayerMatchState
import de.koehlerspeyer.games.kritzelguess.game.multiplayer.MultiplayerOutcome
import de.koehlerspeyer.games.kritzelguess.game.multiplayer.MultiplayerRound
import de.koehlerspeyer.games.kritzelguess.game.multiplayer.MultiplayerUiState
import de.koehlerspeyer.games.kritzelguess.multiplayer.LobbyPlayer
import de.koehlerspeyer.games.kritzelguess.multiplayer.MultiplayerLobbyState
import de.koehlerspeyer.games.kritzelguess.multiplayer.PlayerSymbol

/** What a player's avatar badge says: an icon plus a one- or two-word label. */
internal enum class SeatStatus(val icon: ImageVector, @param:StringRes val label: Int) {
    HOST(Icons.Rounded.Home, R.string.mp_host),
    READY(Icons.Rounded.Check, R.string.mp_ready),
    INCOMPATIBLE(Icons.Rounded.Warning, R.string.mp_version_mismatch),
    WAITING(Icons.Rounded.HourglassEmpty, R.string.mp_not_ready),
    OFFLINE(Icons.Rounded.LinkOff, R.string.mp_disconnected),
    DRAWING(Icons.Rounded.Edit, R.string.mp_drawing),
    RECOGNIZED(Icons.Rounded.Check, R.string.mp_outcome_recognized),
    TIMED_OUT(Icons.Rounded.TimerOff, R.string.mp_outcome_timeout),
    WRITING(Icons.Rounded.TextFields, R.string.writing_detected),
    NO_RESULT(Icons.Rounded.SyncProblem, R.string.mp_result_missing),
    OUT(Icons.Rounded.Close, R.string.mp_eliminated),
    LEFT(Icons.Rounded.Flag, R.string.mp_forfeited),
}

internal fun lobbySeatStatus(player: LobbyPlayer, lobby: MultiplayerLobbyState, state: MultiplayerUiState): SeatStatus =
    when {
        !player.isConnected -> SeatStatus.OFFLINE
        player.id in state.incompatible -> SeatStatus.INCOMPATIBLE
        player.id == lobby.hostId -> SeatStatus.HOST
        player.id in state.ready -> SeatStatus.READY
        else -> SeatStatus.WAITING
    }

internal fun matchSeatStatus(player: MultiplayerMatchPlayer, round: MultiplayerRound?): SeatStatus {
    val outcome = round?.results.orEmpty().firstOrNull { it.playerId == player.id }?.outcome
    return when {
        player.isForfeited || outcome == MultiplayerOutcome.FORFEITED -> SeatStatus.LEFT
        !player.isConnected -> SeatStatus.OFFLINE
        outcome == MultiplayerOutcome.RECOGNIZED -> SeatStatus.RECOGNIZED
        outcome == MultiplayerOutcome.CONNECTION_LOST -> SeatStatus.NO_RESULT
        outcome == MultiplayerOutcome.TIMED_OUT -> SeatStatus.TIMED_OUT
        outcome == MultiplayerOutcome.WRITING_DETECTED -> SeatStatus.WRITING
        player.eliminatedRound != null -> SeatStatus.OUT
        else -> SeatStatus.DRAWING
    }
}

/** Seat index of a match player, so avatars keep the colour they had in the lobby. */
internal fun MultiplayerMatchState.seatOf(playerId: String): Int = players.indexOfFirst { it.id == playerId }

internal fun MultiplayerMatchState.symbolOf(playerId: String): PlayerSymbol =
    players.firstOrNull { it.id == playerId }?.symbol ?: PlayerSymbol.HAT

/** Everyone in the match as small avatars with a status badge. */
@Composable
internal fun MultiplayerParticipantStrip(match: MultiplayerMatchState, modifier: Modifier = Modifier) {
    FlowRow(
        modifier.testTag("multiplayer_participants"),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        match.players.forEachIndexed { seat, player ->
            PlayerBadge(
                name = player.name,
                seat = seat,
                symbol = player.symbol,
                status = matchSeatStatus(player, match.round),
            )
        }
    }
}
