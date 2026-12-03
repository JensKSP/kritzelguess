/*
 * Copyright (c) 2026 Jens Köhler <jens+turbodoodle@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package com.turbodoodle.game.ui

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.turbodoodle.game.R
import com.turbodoodle.game.data.HighScoreEntry
import com.turbodoodle.game.drawing.DrawingCanvas
import com.turbodoodle.game.game.*
import kotlinx.coroutines.delay

@Composable
fun GameScreen(
    viewModel: GameViewModel,
    highScores: List<HighScoreEntry>,
    autoAdvanceSeconds: Int,
    onExit: () -> Unit,
    onHighScores: () -> Unit,
    onReplay: () -> Unit = { viewModel.playAgain() },
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val revision by viewModel.document.version.collectAsStateWithLifecycle()
    var historyOpen by rememberSaveable(state.sessionId, state.roundId) { mutableStateOf(false) }
    var feedbackCount by rememberSaveable(state.sessionId) { mutableIntStateOf(0) }
    var promptShown by rememberSaveable(state.sessionId, state.roundId) { mutableStateOf(false) }
    var showPrompt by remember(state.sessionId, state.roundId) { mutableStateOf(false) }
    val showWrongGuess = rememberWrongGuessFlash(state)
    val haptics = LocalHapticFeedback.current
    LaunchedEffect(state.roundResults.size) {
        if (
            state.roundResults.size > feedbackCount &&
                state.roundResults.lastOrNull()?.outcome == RoundOutcome.RECOGNIZED
        ) {
            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
        }
        feedbackCount = state.roundResults.size
    }
    LaunchedEffect(state.roundId, state.phase) {
        if (state.phase == GamePhase.Drawing && !promptShown) {
            promptShown = true
            showPrompt = true
            delay(1400)
            showPrompt = false
        }
    }
    if (state.phase == GamePhase.GameComplete) {
        GameSummaryContent(state, highScores, onReplay, viewModel::home, onHighScores) {
            viewModel.catalog?.displayName(it) ?: it
        }
        return
    }
    GamePlayContent(
        state,
        viewModel,
        revision,
        showPrompt,
        showWrongGuess,
        onExit,
        { historyOpen = true },
    )
    if (state.terminal)
        RoundResultContent(state, autoAdvanceSeconds, viewModel::nextRound, onExit) {
            historyOpen = true
        }
    if (historyOpen)
        GuessHistoryDialog(
            state.guessHistory,
            state.demo,
            state.drawingEnabled,
            { historyOpen = false },
            { viewModel.catalog?.displayName(it) ?: it },
            state,
        )
}

@Composable
private fun GameHeader(state: GameState, onExit: () -> Unit, promptMaxLines: Int) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        if (state.multiplayer) {
            Text(
                stringResource(R.string.player_turn, state.players[state.currentPlayerIndex]),
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.testTag("current_player"),
            )
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onExit, modifier = Modifier.size(48.dp)) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, stringResource(R.string.exit_game))
            }
            Text(
                stringResource(
                    R.string.round_model_label,
                    state.currentRound,
                    state.totalRounds,
                    modelDifficultyName(state.selectedModel),
                ),
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.labelLarge,
            )
            Text(
                stringResource(R.string.points_label, state.remainingScore),
                modifier = Modifier.testTag("fullscreen_points"),
                style = MaterialTheme.typography.labelLarge,
            )
        }
        Text(
            stringResource(
                R.string.banked_progress,
                state.currentPlayerResults.count { it.outcome == RoundOutcome.RECOGNIZED },
                state.currentPlayerScore,
            ),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Column(Modifier.weight(1f)) {
                Text(
                    stringResource(
                        if (state.phase == GamePhase.WaitingToDraw) {
                            R.string.prompt_hidden_label
                        } else {
                            R.string.draw_label
                        },
                    ),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                )
                Text(
                    if (state.phase == GamePhase.WaitingToDraw) stringResource(R.string.prompt_hidden)
                    else state.target.replace('_', ' ').replaceFirstChar { it.titlecase() },
                    style = MaterialTheme.typography.headlineLarge,
                    maxLines = promptMaxLines,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.testTag("target"),
                )
            }
            Surface(
                Modifier.testTag("fullscreen_time"),
                color = MaterialTheme.colorScheme.secondaryContainer,
                contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                shape = RoundedCornerShape(16.dp),
            ) {
                // A fixed minimum width keeps the prompt from shifting as the digits count down.
                Text(
                    timeText(state.roundTimeLeftMs),
                    modifier = Modifier.widthIn(min = 96.dp).padding(12.dp).testTag("timer"),
                    style = MaterialTheme.typography.titleLarge.copy(fontFeatureSettings = "tnum"),
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

@Composable
private fun DrawingTools(vm: GameViewModel, state: GameState, revision: Long) {
    @Suppress("UNUSED_VARIABLE") val observed = revision
    val editable = state.drawingEnabled && !vm.document.hasActiveStroke
    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        OutlinedButton(
            onClick = vm::undo,
            enabled = editable && vm.document.canUndo,
            modifier = Modifier.weight(1f).heightIn(min = 48.dp),
            contentPadding = PaddingValues(8.dp),
        ) {
            Icon(Icons.AutoMirrored.Rounded.Undo, null, Modifier.size(18.dp))
            Spacer(Modifier.width(4.dp))
            Text(stringResource(R.string.undo), maxLines = 1)
        }
        OutlinedButton(
            onClick = vm::clear,
            enabled = editable && !vm.document.isEmpty,
            modifier = Modifier.weight(1f).heightIn(min = 48.dp),
            contentPadding = PaddingValues(8.dp),
        ) {
            Icon(Icons.Rounded.DeleteOutline, null, Modifier.size(18.dp))
            Spacer(Modifier.width(4.dp))
            Text(stringResource(R.string.clear), maxLines = 1)
        }
        TextButton(
            onClick = vm::skip,
            enabled = state.drawingEnabled,
            modifier = Modifier.heightIn(min = 48.dp),
            contentPadding = PaddingValues(8.dp),
        ) {
            Text(stringResource(R.string.skip), maxLines = 1)
        }
    }
}

@Composable
private fun GuessPanel(state: GameState, vm: GameViewModel, onHistory: () -> Unit) {
    Surface(
        modifier = Modifier.testTag("guess_panel"),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Column(
            Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    stringResource(if (state.demo) R.string.simulated_guesses else R.string.guesses),
                    Modifier.weight(1f),
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                )
                Text(
                    stringResource(R.string.attempt_count, state.guessAttempts),
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 1,
                )
            }
            val remaining = (state.nextGuessAtMs - state.elapsedMilliseconds).coerceAtLeast(0)
            Text(
                if (remaining > 0)
                    stringResource(
                        if (state.guessAttempts == 0) R.string.first_guess_countdown else R.string.next_guess_countdown,
                        remaining / 1000.0,
                    )
                else stringResource(R.string.waiting_new_ink),
                style = MaterialTheme.typography.bodySmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            // Reserve the same row for empty status and predictions so feedback never moves the drawing tools.
            Row(
                Modifier.fillMaxWidth().heightIn(min = 48.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (state.guessHistory.isEmpty())
                    Text(
                        stringResource(
                            when {
                                state.phase == GamePhase.WaitingToDraw -> R.string.press_start_first
                                state.demo -> R.string.demo_no_model
                                else -> R.string.no_guess_yet
                            },
                        ),
                        Modifier.weight(1f).testTag("fullscreen_guess"),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                state.guessHistory.lastOrNull()?.let { prediction ->
                    Text(
                        vm.catalog?.displayName(prediction.label) ?: prediction.label,
                        Modifier.weight(1f).testTag("fullscreen_guess"),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    LinearProgressIndicator(
                        progress = { prediction.confidence },
                        modifier = Modifier.width(64.dp).height(5.dp),
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Text(
                        stringResource(R.string.guess_percentage, (prediction.confidence * 100).toInt()),
                        Modifier.width(40.dp),
                        style = MaterialTheme.typography.labelMedium,
                    )
                }
                TextButton(
                    onClick = onHistory,
                    modifier = Modifier.heightIn(min = 48.dp),
                    contentPadding = PaddingValues(horizontal = 8.dp),
                ) {
                    Text(stringResource(R.string.history_short))
                }
            }
        }
    }
}

@Composable
@Suppress("LongParameterList")
private fun GamePlayContent(
    state: GameState,
    viewModel: GameViewModel,
    revision: Long,
    showPrompt: Boolean,
    showWrongGuess: Boolean,
    onExit: () -> Unit,
    onHistory: () -> Unit,
) {
    BoxWithConstraints(Modifier.fillMaxSize().background(Color.White)) {
        val landscape = maxWidth > maxHeight
        val expandedLandscape = landscape && maxWidth >= 840.dp
        val panelWidth = if (expandedLandscape) 340.dp else 310.dp
        var headerHeight by remember { mutableIntStateOf(0) }
        val headerOffset = with(LocalDensity.current) { headerHeight.toDp() } + 18.dp
        val guessLabel =
            state.guessHistory.lastOrNull()?.label?.let { viewModel.catalog?.displayName(it) ?: it }.orEmpty()
        val playArea =
            if (expandedLandscape) Modifier.fillMaxSize().padding(end = panelWidth + 16.dp) else Modifier.fillMaxSize()
        Box(playArea) {
            key(state.sessionId, state.roundId) {
                DrawingCanvas(
                    viewModel.document,
                    state.drawingEnabled,
                    viewModel::begin,
                    viewModel::point,
                    viewModel::finish,
                    Modifier.fillMaxSize(),
                )
            }
            if (state.phase == GamePhase.WaitingToDraw) ReadyCard(state, viewModel, Modifier.align(Alignment.Center))
            PromptFlash(showPrompt && state.phase == GamePhase.Drawing, state.target, Modifier.align(Alignment.Center))
            if (landscape) {
                WrongGuessFlash(
                    showWrongGuess,
                    guessLabel,
                    viewModel.config.wrongGuessPenalty,
                    Modifier.align(Alignment.TopStart)
                        .padding(start = 12.dp, top = 12.dp, end = if (expandedLandscape) 12.dp else panelWidth + 24.dp)
                        .widthIn(max = 360.dp)
                        .fillMaxWidth(),
                )
            }
        }
        if (landscape) {
            // The panel never grows into the canvas: status and guesses on top, the drawing tools
            // pinned to the bottom edge where the hand rests.
            Surface(
                Modifier.align(Alignment.CenterEnd).padding(8.dp).width(panelWidth).fillMaxHeight(),
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                shadowElevation = 2.dp,
            ) {
                FillingScrollColumn(
                    contentPadding = PaddingValues(12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    horizontalAlignment = Alignment.Start,
                ) {
                    GameHeader(state, onExit, promptMaxLines = 2)
                    GuessPanel(state, viewModel, onHistory)
                    Spacer(Modifier.weight(1f))
                    CapabilityNote(state.demo)
                    DrawingTools(viewModel, state, revision)
                }
            }
        } else {
            Surface(
                Modifier.align(Alignment.TopCenter)
                    .padding(12.dp)
                    .widthIn(max = 600.dp)
                    .fillMaxWidth()
                    .onSizeChanged { headerHeight = it.height }
                    .testTag("game_header_panel"),
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                shadowElevation = 2.dp,
            ) {
                Column(Modifier.padding(8.dp)) {
                    GameHeader(state, onExit, promptMaxLines = 1)
                    CapabilityNote(state.demo)
                }
            }
            // Keep the banner beside the canvas in hit testing so new strokes pass through it.
            WrongGuessFlash(
                showWrongGuess,
                guessLabel,
                viewModel.config.wrongGuessPenalty,
                Modifier.align(Alignment.TopCenter)
                    .offset(y = headerOffset)
                    .padding(horizontal = 12.dp)
                    .widthIn(max = 360.dp)
                    .fillMaxWidth(),
            )
            Surface(
                Modifier.align(Alignment.BottomCenter).padding(12.dp).widthIn(max = 600.dp).fillMaxWidth(),
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                shadowElevation = 2.dp,
            ) {
                Column(Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    GuessPanel(state, viewModel, onHistory)
                    DrawingTools(viewModel, state, revision)
                }
            }
        }
    }
}

@Composable
private fun ReadyCard(state: GameState, viewModel: GameViewModel, modifier: Modifier = Modifier) {
    Surface(
        modifier.padding(24.dp).widthIn(max = 360.dp),
        shape = MaterialTheme.shapes.extraLarge,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        shadowElevation = 4.dp,
    ) {
        Column(
            Modifier.padding(28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text(stringResource(R.string.ready_title), style = MaterialTheme.typography.headlineLarge)
            if (state.multiplayer) {
                Text(
                    stringResource(R.string.pass_to_player, state.players[state.currentPlayerIndex]),
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.testTag("player_handoff"),
                )
            }
            Text(stringResource(R.string.start_hint), style = MaterialTheme.typography.bodyLarge)
            Button(
                onClick = viewModel::startRound,
                enabled = state.roundStartEnabled,
                modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp).testTag("start_round"),
                shape = MaterialTheme.shapes.medium,
            ) {
                Text(stringResource(R.string.start_round))
            }
        }
    }
}

@Composable internal fun timeText(ms: Long): String = stringResource(R.string.time_value, ms / 1000.0)

private fun humanizePrompt(label: String): String = label.replace('_', ' ').replaceFirstChar { it.titlecase() }

@Composable
private fun modelDifficultyName(model: com.turbodoodle.game.ml.DoodleModel): String =
    stringResource(
        when (model) {
            com.turbodoodle.game.ml.DoodleModel.QUICK_DRAW_100 -> R.string.mode_easy
            com.turbodoodle.game.ml.DoodleModel.QUICK_DRAW_200 -> R.string.mode_medium
            com.turbodoodle.game.ml.DoodleModel.QUICK_DRAW_345 -> R.string.mode_difficult
        },
    )
