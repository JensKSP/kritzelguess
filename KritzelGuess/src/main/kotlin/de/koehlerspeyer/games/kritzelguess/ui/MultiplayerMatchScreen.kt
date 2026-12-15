/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui

import android.os.SystemClock
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.LinkOff
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import de.koehlerspeyer.games.kritzelguess.R
import de.koehlerspeyer.games.kritzelguess.game.GameFormat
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
    isLeaveConfirming: Boolean = false,
) {
    ImmersiveGame()
    val match = checkNotNull(ui.match)
    val now by
        produceState(SystemClock.elapsedRealtime()) {
            while (isActive) {
                delay(MULTIPLAYER_UI_TICK_MS)
                value = SystemClock.elapsedRealtime()
            }
        }
    val hostNowMs = now + ui.clockOffsetMs
    Box(Modifier.fillMaxSize()) {
        when (match.phase) {
            MultiplayerMatchPhase.DRAWING,
            MultiplayerMatchPhase.COLLECTING -> {
                MultiplayerDrawing(controller = controller, ui = ui, lobby = lobby, onLeave = onLeave)
            }
            MultiplayerMatchPhase.PREPARING,
            MultiplayerMatchPhase.COUNTDOWN -> {
                val local by controller.game.state.collectAsStateWithLifecycle()
                MultiplayerPreparation(
                    ui = ui,
                    lobby = lobby,
                    hostNowMs = hostNowMs,
                    hasLocalError = local.error != null,
                    actions =
                        PreparationActions(
                            retry = controller::retryPreparation,
                            remove = controller.session::kick,
                            leave = onLeave,
                        ),
                )
            }
            MultiplayerMatchPhase.REVEAL,
            MultiplayerMatchPhase.COMPLETE,
            MultiplayerMatchPhase.INTERRUPTED -> {
                MultiplayerReveal(
                    ui = ui,
                    lobby = lobby,
                    hostNowMs = hostNowMs,
                    actions =
                        RevealActions(
                            next = controller::next,
                            returnToLobby = controller::returnToLobby,
                            leave = onLeave,
                        ),
                )
            }
        }
    }
    // The leave confirmation wins over the pause popup; cancelling it brings the pause popup back.
    if (!isLeaveConfirming) {
        MatchPauseDialog(controller = controller, ui = ui, lobby = lobby, hostNowMs = hostNowMs, onLeave = onLeave)
    }
}

@Composable
private fun MatchPauseDialog(
    controller: MultiplayerViewModel,
    ui: MultiplayerUiState,
    lobby: MultiplayerLobbyState,
    hostNowMs: Long,
    onLeave: () -> Unit,
) {
    val resumeAtMs by controller.game.networkResumeAtMs.collectAsStateWithLifecycle()
    MultiplayerPauseDialog(
        ui = ui,
        lobby = lobby,
        hostNowMs = hostNowMs,
        actions = PauseActions(remove = controller.session::kick, leave = onLeave),
        isResuming = resumeAtMs != null,
    )
}

// Shown outside a pause, e.g. when an eliminated guest drops out: the match goes on, but everyone sees who is gone.
@Composable
internal fun MissingPlayersPill(ui: MultiplayerUiState) {
    if (ui.match?.isPaused != true && ui.missingPlayerNames.isNotEmpty()) {
        StatusPill(
            icon = Icons.Rounded.LinkOff,
            text = stringResource(R.string.mp_missing_players, ui.missingPlayerNames.joinToString()),
            modifier = Modifier.testTag("multiplayer_missing_players"),
            color = MaterialTheme.colorScheme.errorContainer,
        )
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
    if (lobby.selfId !in match.round?.participantIds.orEmpty()) {
        MultiplayerSpectator(ui, onLeave)
        return
    }
    val local by controller.game.state.collectAsStateWithLifecycle()
    val revision by controller.game.document.version.collectAsStateWithLifecycle()
    val visible = local.copy(isPaused = local.isPaused || match.isPaused)
    var isHistoryShown by remember(match.matchId, match.round?.number) { mutableStateOf(false) }
    Box(Modifier.fillMaxSize().testTag("multiplayer_drawing")) {
        GamePlayContent(
            presentation =
                GamePresentation(
                    state = visible,
                    viewModel = controller.game,
                    revision = revision,
                    isShowPrompt = rememberPromptFlash(visible),
                    isShowWrongGuess = rememberWrongGuessFlash(visible),
                    isShowCheer = rememberCheer(visible),
                ),
            onExit = onLeave,
            onHistory = { isHistoryShown = true },
            extras = multiplayerDrawingExtras(state = local, match = match, ui = ui, selfId = lobby.selfId),
        )
    }
    if (isHistoryShown) {
        val names = rememberDoodleNames()
        GuessHistoryDialog(
            history = visible.guessHistory,
            isDemo = visible.isDemo,
            onClose = { isHistoryShown = false },
            displayName = names::displayName,
            state = visible,
        )
    }
}

internal fun multiplayerDrawingExtras(
    state: GameState,
    match: MultiplayerMatchState,
    ui: MultiplayerUiState,
    selfId: String,
): GamePlayExtras =
    GamePlayExtras(
        isSkipAllowed = false,
        result =
            if (state.phase == GamePhase.Recognized) {
                {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        RecognitionStatus(isRecognized = true, match = match, selfId = selfId)
                        if (match.phase == MultiplayerMatchPhase.COLLECTING) {
                            StatusPill(null, stringResource(R.string.mp_collecting), isBusy = true)
                        }
                    }
                }
            } else {
                null
            },
    ) {
        Column(Modifier.padding(top = 6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            MultiplayerParticipantStrip(match)
            if (match.phase == MultiplayerMatchPhase.COLLECTING && state.phase != GamePhase.Recognized) {
                StatusPill(null, stringResource(R.string.mp_collecting), isBusy = true)
            }
            MissingPlayersPill(ui)
        }
    }

@Composable
private fun RecognitionStatus(isRecognized: Boolean, match: MultiplayerMatchState, selfId: String) {
    // The local recognizer said yes; the host confirms before it counts.
    if (!isRecognized) return
    val isAccepted =
        match.round?.results.orEmpty().any { it.playerId == selfId && it.outcome == MultiplayerOutcome.RECOGNIZED }
    if (isAccepted) {
        StatusPill(
            icon = Icons.Rounded.CheckCircle,
            text = stringResource(R.string.mp_outcome_recognized),
            color = SuccessGreen,
            modifier = Modifier.testTag("multiplayer_recognized"),
        )
    } else {
        StatusPill(null, stringResource(R.string.mp_confirming), isBusy = true)
    }
}

@Composable
private fun MultiplayerSpectator(ui: MultiplayerUiState, onLeave: () -> Unit) {
    // Eliminated players watch: they see the object and everyone's progress, not the drawings.
    val match = checkNotNull(ui.match)
    MatchCard(Modifier.testTag("multiplayer_spectating")) {
        HeroIcon(
            icon = Icons.Rounded.Visibility,
            container = MaterialTheme.colorScheme.primaryContainer,
            content = MaterialTheme.colorScheme.onPrimaryContainer,
        )
        Text(
            stringResource(R.string.mp_spectating),
            style = MaterialTheme.typography.titleLarge,
            textAlign = TextAlign.Center,
        )
        match.round?.let { round ->
            Text(roundLabel(match), style = MaterialTheme.typography.labelLarge)
            Text(
                text = doodleName(round.targetId),
                style = MaterialTheme.typography.headlineMedium,
                textAlign = TextAlign.Center,
                modifier = Modifier.markerUnderline(MaterialTheme.colorScheme.secondaryContainer),
            )
        }
        MultiplayerParticipantStrip(match)
        MissingPlayersPill(ui)
        LeaveTextButton(onLeave)
    }
}

/** Loading spinner while devices warm up, then a 3-2-1 ring until everyone starts together. */
@Composable
internal fun MultiplayerPreparation(
    ui: MultiplayerUiState,
    lobby: MultiplayerLobbyState,
    hostNowMs: Long,
    hasLocalError: Boolean,
    actions: PreparationActions,
) {
    val match = checkNotNull(ui.match)
    MatchCard(Modifier.testTag("multiplayer_preparing")) {
        if (match.round != null) Text(roundLabel(match), style = MaterialTheme.typography.titleMedium)
        val start = match.round?.startsAtMs?.plus(match.accumulatedPauseMs)
        val current = match.pausedAtMs ?: hostNowMs
        if (start == null) {
            CircularProgressIndicator(Modifier.size(72.dp), strokeWidth = 6.dp)
            Text(stringResource(R.string.mp_preparing), style = MaterialTheme.typography.headlineSmall)
        } else {
            val remainingMs = (start - current).coerceIn(minimumValue = 0, maximumValue = COUNTDOWN_RING_MS)
            val seconds = ((remainingMs + MILLIS_PER_SECOND - 1) / MILLIS_PER_SECOND).toInt()
            val description = stringResource(R.string.mp_countdown, seconds)
            CountdownRing(
                seconds = seconds,
                fraction = remainingMs / COUNTDOWN_RING_MS.toFloat(),
                modifier = Modifier.semantics { contentDescription = description },
                size = 112.dp,
            )
            Text(stringResource(R.string.mp_get_ready), style = MaterialTheme.typography.headlineSmall)
        }
        MultiplayerParticipantStrip(match)
        MissingPlayersPill(ui)
        PreparationProblems(ui = ui, lobby = lobby, hasLocalError = hasLocalError, actions = actions)
        LeaveTextButton(actions.leave)
    }
}

@Composable
private fun PreparationProblems(
    ui: MultiplayerUiState,
    lobby: MultiplayerLobbyState,
    hasLocalError: Boolean,
    actions: PreparationActions,
) {
    val match = checkNotNull(ui.match)
    ui.notice?.let {
        StatusPill(Icons.Rounded.Warning, stringResource(it), color = MaterialTheme.colorScheme.errorContainer)
    }
    if (hasLocalError) {
        StatusPill(
            Icons.Rounded.Warning,
            stringResource(R.string.mp_network_error),
            color = MaterialTheme.colorScheme.errorContainer,
        )
    }
    val hasIssue = ui.isPreparationTimedOut || hasLocalError || ui.notice != null
    if (!hasIssue || match.isPaused) return
    Button(
        onClick = actions.retry,
        modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp).testTag("multiplayer_retry"),
    ) {
        Icon(Icons.Rounded.Replay, contentDescription = null)
        Text(stringResource(R.string.mp_retry), Modifier.padding(start = 8.dp))
    }
    // A stuck device can be taken out of the match so the others can play on.
    if (lobby.isHost) {
        match.players
            .filter { it.id != lobby.selfId && !it.isForfeited }
            .forEach { player ->
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    PlayerAvatar(
                        name = player.name,
                        seat = match.seatOf(player.id),
                        symbol = player.symbol,
                        status = matchSeatStatus(player, match.round),
                        size = 40.dp,
                    )
                    Text(player.name, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                    RemoveButton(player.name) { actions.remove(player.id) }
                }
            }
    }
}

/** A centred sticker card that fills small screens and scrolls when it must. */
@Composable
internal fun MatchCard(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    FillingScrollColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(20.dp)) {
        StickerCard(modifier.widthIn(max = 480.dp).fillMaxWidth()) {
            Column(
                Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                content()
            }
        }
    }
}

@Composable
internal fun roundLabel(match: MultiplayerMatchState): String {
    val number = match.round?.number ?: 0
    return if (match.settings.format == GameFormat.POINTS_CHALLENGE) {
        stringResource(R.string.round_label, number, match.settings.rounds)
    } else {
        stringResource(R.string.mp_survival_round, number)
    }
}

private const val MULTIPLAYER_UI_TICK_MS = 50L
private const val COUNTDOWN_RING_MS = 3_000L
