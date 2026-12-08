/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui

import android.os.SystemClock
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import de.koehlerspeyer.games.kritzelguess.R
import de.koehlerspeyer.games.kritzelguess.drawing.DrawingCallbacks
import de.koehlerspeyer.games.kritzelguess.drawing.DrawingCanvas
import de.koehlerspeyer.games.kritzelguess.game.GamePhase
import de.koehlerspeyer.games.kritzelguess.game.GameState
import de.koehlerspeyer.games.kritzelguess.game.multiplayer.MultiplayerMatchPhase
import de.koehlerspeyer.games.kritzelguess.game.multiplayer.MultiplayerMatchState
import de.koehlerspeyer.games.kritzelguess.game.multiplayer.MultiplayerOutcome
import de.koehlerspeyer.games.kritzelguess.game.multiplayer.MultiplayerUiState
import de.koehlerspeyer.games.kritzelguess.game.multiplayer.MultiplayerViewModel
import de.koehlerspeyer.games.kritzelguess.multiplayer.MultiplayerLobbyState
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive

@Composable
internal fun MultiplayerMatchScreen(
    controller: MultiplayerViewModel,
    ui: MultiplayerUiState,
    lobby: MultiplayerLobbyState,
    onLeave: () -> Unit,
) {
    val match = checkNotNull(ui.match)
    val now by
        produceState(SystemClock.elapsedRealtime()) {
            while (isActive) {
                delay(MULTIPLAYER_UI_TICK_MS)
                value = SystemClock.elapsedRealtime()
            }
        }
    Column(Modifier.fillMaxSize()) {
        MultiplayerPauseStatus(
            ui = ui,
            lobby = lobby,
            hostNowMs = now + ui.clockOffsetMs,
            onRemove = controller.session::kick,
        )
        MultiplayerMissingStatus(ui)
        Box(Modifier.weight(1f)) {
            when (match.phase) {
                MultiplayerMatchPhase.DRAWING,
                MultiplayerMatchPhase.COLLECTING ->
                    MultiplayerDrawing(controller = controller, ui = ui, lobby = lobby, onLeave = onLeave)
                MultiplayerMatchPhase.PREPARING,
                MultiplayerMatchPhase.COUNTDOWN ->
                    MultiplayerPreparation(
                        controller = controller,
                        ui = ui,
                        lobby = lobby,
                        now = now,
                        onLeave = onLeave,
                    )
                MultiplayerMatchPhase.REVEAL,
                MultiplayerMatchPhase.COMPLETE,
                MultiplayerMatchPhase.INTERRUPTED ->
                    MultiplayerReveal(
                        controller = controller,
                        ui = ui,
                        lobby = lobby,
                        hostNowMs = now + ui.clockOffsetMs,
                        onLeave = onLeave,
                    )
            }
        }
    }
}

@Composable
private fun MultiplayerMissingStatus(ui: MultiplayerUiState) {
    if (ui.match?.isPaused != true && ui.missingPlayerNames.isNotEmpty()) {
        Text(
            stringResource(R.string.mp_missing_players, ui.missingPlayerNames.joinToString()),
            modifier = Modifier.fillMaxWidth().padding(12.dp).testTag("multiplayer_missing_players"),
            style = MaterialTheme.typography.bodySmall,
        )
    }
}

@Composable
private fun MultiplayerPauseStatus(
    ui: MultiplayerUiState,
    lobby: MultiplayerLobbyState,
    hostNowMs: Long,
    onRemove: (String) -> Unit,
) {
    val match = ui.match ?: return
    val pausedAt = match.pausedAtMs ?: return
    val remaining =
        ((pausedAt + RECONNECT_GRACE_MS - hostNowMs).coerceAtLeast(0) + MILLIS_PER_SECOND - 1) / MILLIS_PER_SECOND
    Column(Modifier.fillMaxWidth().padding(12.dp).testTag("multiplayer_paused")) {
        Text(
            stringResource(R.string.mp_connection_pause, remaining.toInt()),
            style = MaterialTheme.typography.titleMedium,
        )
        val explanation =
            when {
                !lobby.isHost && lobby.isIsolated -> R.string.mp_host_missing
                lobby.isIsolated -> R.string.mp_you_isolated
                else -> R.string.mp_resume_automatic
            }
        Text(stringResource(explanation), style = MaterialTheme.typography.bodySmall)
        val missing = ui.missingPlayerNames
        if (missing.isNotEmpty()) {
            Text(
                stringResource(R.string.mp_missing_players, missing.joinToString()),
                modifier = Modifier.testTag("multiplayer_missing_players"),
            )
        }
        MultiplayerPauseRemovals(lobby, onRemove)
    }
}

@Composable
private fun MultiplayerPauseRemovals(lobby: MultiplayerLobbyState, onRemove: (String) -> Unit) {
    if (lobby.isHost && !lobby.isIsolated) {
        lobby.players
            .filter { it.id in lobby.missingPlayerIds && it.id != lobby.selfId }
            .forEach { player ->
                TextButton(onClick = { onRemove(player.id) }, modifier = Modifier.testTag("pause_kick_${player.id}")) {
                    Text("${stringResource(R.string.mp_remove)}: ${player.name}")
                }
            }
    }
}

@Composable
private fun MultiplayerDrawing(
    controller: MultiplayerViewModel,
    ui: MultiplayerUiState,
    lobby: MultiplayerLobbyState,
    onLeave: () -> Unit,
) {
    val match = checkNotNull(ui.match)
    val local by controller.game.state.collectAsStateWithLifecycle()
    val revision by controller.game.document.version.collectAsStateWithLifecycle()
    val isPaused = match.isPaused
    val visible = local.copy(isPaused = local.isPaused || isPaused)
    var isHistoryShown by remember(match.matchId, match.round?.number) { mutableStateOf(false) }
    Column(
        Modifier.fillMaxSize().padding(12.dp).testTag("multiplayer_drawing"),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        MultiplayerParticipantStrip(match)
        if (lobby.selfId in match.round?.participantIds.orEmpty()) {
            GameHeader(visible, onLeave, promptMaxLines = 1)
            DrawingCanvas(
                document = controller.game.document,
                enabled = visible.isDrawingEnabled,
                callbacks =
                    DrawingCallbacks(
                        onBegin = controller.game::begin,
                        onPoint = controller.game::point,
                        onFinish = controller.game::finish,
                    ),
                modifier = Modifier.fillMaxWidth().weight(1f).testTag("multiplayer_canvas"),
            )
            GuessPanel(visible) { isHistoryShown = true }
            MultiplayerRecognitionStatus(local, match, lobby.selfId)
            DrawingTools(vm = controller.game, state = visible, revision = revision, allowSkip = false)
        } else {
            Text(stringResource(R.string.mp_spectating), style = MaterialTheme.typography.titleLarge)
            match.round?.let { round ->
                Text(stringResource(R.string.mp_survival_round, round.number))
                Text(doodleName(round.targetId), style = MaterialTheme.typography.headlineMedium)
            }
            TextButton(onClick = onLeave) { Text(stringResource(R.string.mp_leave)) }
        }
        if (match.phase == MultiplayerMatchPhase.COLLECTING) {
            Text(stringResource(R.string.mp_collecting))
        }
    }
    if (isHistoryShown) {
        MultiplayerGuessHistory(visible) { isHistoryShown = false }
    }
}

@Composable
private fun MultiplayerGuessHistory(local: GameState, onDismiss: () -> Unit) {
    val names = rememberDoodleNames()
    GuessHistoryDialog(
        history = local.guessHistory,
        isDemo = local.isDemo,
        onClose = onDismiss,
        displayName = names::displayName,
        state = local,
    )
}

@Composable
private fun MultiplayerRecognitionStatus(local: GameState, match: MultiplayerMatchState, selfId: String) {
    if (local.phase == GamePhase.Recognized) {
        val isAccepted =
            match.round?.results.orEmpty().any { it.playerId == selfId && it.outcome == MultiplayerOutcome.RECOGNIZED }
        Text(stringResource(if (isAccepted) R.string.mp_outcome_recognized else R.string.mp_confirming))
    }
}

@Composable
private fun MultiplayerPreparation(
    controller: MultiplayerViewModel,
    ui: MultiplayerUiState,
    lobby: MultiplayerLobbyState,
    now: Long,
    onLeave: () -> Unit,
) {
    val match = checkNotNull(ui.match)
    val local by controller.game.state.collectAsStateWithLifecycle()
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp).testTag("multiplayer_preparing"),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text(stringResource(R.string.mp_play_together), style = MaterialTheme.typography.headlineSmall)
        MultiplayerParticipantStrip(match)
        val start = match.round?.startsAtMs?.plus(match.accumulatedPauseMs)
        val hostNowMs = match.pausedAtMs ?: now + ui.clockOffsetMs
        val countdown = ((start ?: hostNowMs) - hostNowMs + MILLIS_PER_SECOND - 1).coerceAtLeast(0) / MILLIS_PER_SECOND
        val text =
            if (start == null) {
                stringResource(R.string.mp_preparing)
            } else {
                stringResource(R.string.mp_countdown, countdown.toInt())
            }
        Text(text, style = MaterialTheme.typography.headlineLarge)
        ui.notice?.let { Text(stringResource(it), color = MaterialTheme.colorScheme.error) }
        if (local.error != null) {
            Text(stringResource(R.string.mp_network_error), color = MaterialTheme.colorScheme.error)
        }
        val hasPreparationIssue = ui.isPreparationTimedOut || local.error != null || ui.notice != null
        if (hasPreparationIssue && !match.isPaused) {
            Button(onClick = controller::retryPreparation, modifier = Modifier.testTag("multiplayer_retry")) {
                Text(stringResource(R.string.mp_retry))
            }
        }
        if (lobby.isHost) {
            match.players
                .filter { it.id != lobby.selfId && !it.isForfeited }
                .forEach { player ->
                    TextButton(onClick = { controller.session.kick(player.id) }) {
                        Text("${stringResource(R.string.mp_remove)}: ${player.name}")
                    }
                }
        }
        TextButton(onClick = onLeave) { Text(stringResource(R.string.mp_leave)) }
    }
}

@Composable
internal fun MultiplayerParticipantStrip(match: MultiplayerMatchState) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        match.players.forEach { player ->
            val result = match.round?.results.orEmpty().firstOrNull { it.playerId == player.id }
            val label =
                when {
                    player.isForfeited -> R.string.mp_forfeited
                    !player.isConnected -> R.string.mp_disconnected
                    result?.outcome == MultiplayerOutcome.RECOGNIZED -> R.string.mp_outcome_recognized
                    result?.outcome == MultiplayerOutcome.CONNECTION_LOST -> R.string.mp_result_missing
                    result?.outcome == MultiplayerOutcome.TIMED_OUT -> R.string.mp_outcome_timeout
                    result?.outcome == MultiplayerOutcome.WRITING_DETECTED -> R.string.writing_detected
                    player.eliminatedRound != null -> R.string.mp_eliminated
                    else -> R.string.mp_drawing
                }
            Text("${player.name}: ${stringResource(label)}", style = MaterialTheme.typography.labelMedium)
        }
    }
}

private const val MULTIPLAYER_UI_TICK_MS = 50L
private const val RECONNECT_GRACE_MS = 20_000L
