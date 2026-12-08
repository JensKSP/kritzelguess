/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.HourglassEmpty
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import de.koehlerspeyer.games.kritzelguess.R
import de.koehlerspeyer.games.kritzelguess.game.multiplayer.MultiplayerLimits
import de.koehlerspeyer.games.kritzelguess.game.multiplayer.MultiplayerMatchState
import de.koehlerspeyer.games.kritzelguess.game.multiplayer.MultiplayerUiState
import de.koehlerspeyer.games.kritzelguess.multiplayer.MultiplayerLobbyState

/** Between rounds: the automatic countdown, Next (or Results after the last round) and a quiet way out. */
@Composable
internal fun RoundButtons(
    ui: MultiplayerUiState,
    lobby: MultiplayerLobbyState,
    hostNowMs: Long,
    actions: RevealActions,
) {
    val match = checkNotNull(ui.match)
    // Spectators only watch: the reveal moves on without them.
    val isContinueAllowed = match.isMatchFinished || match.activePlayers.any { it.id == lobby.selfId }
    val isWaiting = !match.isMatchFinished && lobby.selfId in ui.ready
    Column(
        Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        if (!match.isMatchFinished) AutoContinue(match, hostNowMs)
        if (isContinueAllowed) NextButton(match, isWaiting, actions.next)
        if (isContinueAllowed && isWaiting) {
            StatusPill(Icons.Rounded.HourglassEmpty, stringResource(R.string.mp_waiting_others))
        }
        LeaveTextButton(actions.leave)
    }
}

@Composable
private fun NextButton(match: MultiplayerMatchState, isWaiting: Boolean, onNext: () -> Unit) {
    Button(
        onClick = onNext,
        enabled = !match.isPaused && !isWaiting,
        modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp).testTag("multiplayer_next"),
    ) {
        // After pressing it the button says Ready with a tick, so the player sees their choice was taken.
        val (icon, label) =
            when {
                match.isMatchFinished -> Icons.Rounded.EmojiEvents to R.string.mp_match_results
                isWaiting -> Icons.Rounded.CheckCircle to R.string.mp_ready
                else -> Icons.AutoMirrored.Rounded.ArrowForward to R.string.mp_next_ready
            }
        Icon(icon, contentDescription = null)
        Text(stringResource(label), Modifier.padding(start = 8.dp), style = MaterialTheme.typography.titleMedium)
    }
}

/** After the match: the host takes everyone back to the lobby; guests wait for that or leave. */
@Composable
internal fun FinalButtons(isHost: Boolean, actions: RevealActions) {
    Column(
        Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        if (isHost) {
            Button(
                onClick = actions.returnToLobby,
                modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp).testTag("multiplayer_return_lobby"),
            ) {
                Icon(Icons.Rounded.Replay, contentDescription = null)
                Text(
                    stringResource(R.string.mp_return_lobby),
                    Modifier.padding(start = 8.dp),
                    style = MaterialTheme.typography.titleMedium,
                )
            }
        } else {
            StatusPill(Icons.Rounded.HourglassEmpty, stringResource(R.string.mp_wait_host))
        }
        OutlinedButton(
            onClick = actions.leave,
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
            border = inkBorder(),
        ) {
            Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = null)
            Text(stringResource(R.string.mp_leave), Modifier.padding(start = 8.dp))
        }
    }
}

@Composable
private fun AutoContinue(match: MultiplayerMatchState, hostNowMs: Long) {
    // The shared reveal moves on by itself after REVEAL_PLAYBACK_MS; the bar shows how much of it is left.
    val deadline = match.phaseDeadlineAtMs ?: return
    val current = match.pausedAtMs ?: hostNowMs
    val remainingMs =
        (deadline - current).coerceIn(minimumValue = 0, maximumValue = MultiplayerLimits.REVEAL_PLAYBACK_MS)
    val seconds = ((remainingMs + MILLIS_PER_SECOND - 1) / MILLIS_PER_SECOND).toInt()
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(stringResource(R.string.mp_auto_continue, seconds), style = MaterialTheme.typography.labelLarge)
        LinearProgressIndicator(
            progress = { remainingMs / MultiplayerLimits.REVEAL_PLAYBACK_MS.toFloat() },
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

/** When nobody succeeded the example is shown; players can still open their own time-lapse here. */
@Composable
internal fun OwnReplayDialog(match: MultiplayerMatchState, entries: List<MultiplayerReplayEntry>, onClose: () -> Unit) {
    MultiplayerDialog(
        icon = {
            HeroIcon(
                icon = Icons.Rounded.Movie,
                container = MaterialTheme.colorScheme.primaryContainer,
                content = MaterialTheme.colorScheme.onPrimaryContainer,
            )
        },
        title = stringResource(R.string.mp_view_drawing),
        onDismiss = onClose,
    ) {
        CompositionLocalProvider(LocalMultiplayerReplayPause provides match.isPaused) { MultiplayerReplayGrid(entries) }
        Button(onClick = onClose, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
            Text(stringResource(R.string.close))
        }
    }
}
