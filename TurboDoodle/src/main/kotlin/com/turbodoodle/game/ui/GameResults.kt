/*
 * Copyright (c) 2026 Jens Köhler <jens+turbodoodle@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package com.turbodoodle.game.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.turbodoodle.game.R
import com.turbodoodle.game.data.HighScoreEntry
import com.turbodoodle.game.game.*
import kotlinx.coroutines.delay

@Composable
internal fun RoundResultContent(
    state: GameState,
    autoAdvanceSeconds: Int,
    onNext: () -> Unit,
    onExit: () -> Unit,
    onHistory: () -> Unit,
) {
    val result = state.roundResults.last()
    val recognized = result.outcome == RoundOutcome.RECOGNIZED
    val canAutoAdvance = recognized && !state.allTurnsFinished && autoAdvanceSeconds > 0
    var autoAdvance by remember(result, autoAdvanceSeconds) { mutableStateOf(canAutoAdvance) }
    var secondsLeft by remember(result, autoAdvanceSeconds) { mutableIntStateOf(autoAdvanceSeconds) }
    var shown by remember(result) { mutableStateOf(false) }
    LaunchedEffect(result) { shown = true }
    LaunchedEffect(result, autoAdvance) {
        if (!autoAdvance) return@LaunchedEffect
        while (secondsLeft > 0) {
            delay(1000)
            secondsLeft--
        }
        onNext()
    }
    val scale by animateFloatAsState(if (shown) 1f else .85f, spring(), label = "success")
    Dialog(onDismissRequest = onExit) {
        Surface(
            shape = RoundedCornerShape(32.dp),
            modifier =
                Modifier.widthIn(max = 460.dp).graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                },
        ) {
            Column(
                Modifier.verticalScroll(rememberScrollState()).padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    stringResource(R.string.result_caption),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                )
                if (state.multiplayer)
                    Text(state.players[result.playerIndex], style = MaterialTheme.typography.titleLarge)
                if (recognized)
                    Icon(
                        Icons.Rounded.CheckCircle,
                        null,
                        Modifier.size(56.dp),
                        tint = MaterialTheme.colorScheme.primary,
                    )
                Text(
                    outcomeText(result.outcome),
                    style = MaterialTheme.typography.headlineLarge,
                    modifier = Modifier.testTag("result_title"),
                )
                Text(humanizeLabel(result.target), style = MaterialTheme.typography.titleLarge)
                Text(
                    stringResource(R.string.floating_points, result.points),
                    style = MaterialTheme.typography.displaySmall,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.testTag("round_points_awarded"),
                )
                Text(stringResource(R.string.result_time_points, timeText(result.elapsedMilliseconds), result.points))
                Text(
                    stringResource(
                        if (state.demo && recognized) R.string.demo_result_note
                        else if (recognized) R.string.recognized_note else R.string.zero_note,
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                )
                if (autoAdvance) {
                    Text(
                        stringResource(R.string.auto_advance_countdown, secondsLeft),
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.testTag("auto_advance_countdown"),
                    )
                    TextButton(
                        onClick = { autoAdvance = false },
                        modifier = Modifier.testTag("cancel_auto_advance"),
                    ) {
                        Text(stringResource(R.string.cancel_auto_advance))
                    }
                }
                TextButton(onClick = onHistory, modifier = Modifier.testTag("result_history")) {
                    Text(stringResource(R.string.guess_history))
                }
                Button(onClick = onNext, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) {
                    Text(
                        stringResource(
                            when {
                                state.allTurnsFinished -> R.string.view_summary
                                state.multiplayer -> R.string.next_player
                                else -> R.string.next_round
                            },
                        ),
                    )
                }
            }
        }
    }
}

@Composable
internal fun GameSummaryContent(
    state: GameState,
    highScores: List<HighScoreEntry>,
    onReplay: () -> Unit,
    onHome: () -> Unit,
    onHighScores: () -> Unit,
    displayName: (String) -> String,
) {
    var historyRound by rememberSaveable { mutableStateOf<Int?>(null) }
    historyRound?.let { index ->
        GuessHistoryDialog(
            state.roundResults[index].guessHistory,
            state.demo,
            false,
            { historyRound = null },
            displayName,
        )
    }
    BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        val expanded = maxWidth >= 900.dp && maxHeight >= 600.dp && maxWidth > maxHeight
        if (expanded) {
            // Results and leaderboard share one centre line instead of hanging from the top edge.
            Row(
                Modifier.widthIn(max = 1600.dp).fillMaxHeight().padding(horizontal = 32.dp),
                horizontalArrangement = Arrangement.spacedBy(32.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                FillingScrollColumn(
                    Modifier.weight(1.7f).fillMaxHeight(),
                    contentPadding = PaddingValues(vertical = 24.dp),
                ) {
                    SummaryPanel(
                        state,
                        true,
                        onReplay,
                        onHome,
                        onHighScores,
                        displayName,
                        { historyRound = it },
                        Modifier.fillMaxWidth(),
                    )
                }
                LeaderboardPanel(highScores, Modifier.weight(1f).padding(vertical = 24.dp))
            }
        } else {
            Column(
                Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                SummaryPanel(
                    state,
                    false,
                    onReplay,
                    onHome,
                    onHighScores,
                    displayName,
                    { historyRound = it },
                    Modifier.widthIn(max = 680.dp).fillMaxWidth(),
                )
            }
        }
    }
}

@Composable
private fun SummaryPanel(
    state: GameState,
    compact: Boolean,
    onReplay: () -> Unit,
    onHome: () -> Unit,
    onHighScores: () -> Unit,
    displayName: (String) -> String,
    onHistory: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(if (compact) 10.dp else 16.dp),
    ) {
        Text(
            stringResource(R.string.summary_caption),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary,
        )
        Text(summaryTitle(state), style = MaterialTheme.typography.headlineLarge)
        if (state.multiplayer) PlayerScores(state)
        else
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                SummaryMetric(state.totalScore.toString(), stringResource(R.string.total_points))
                SummaryMetric(
                    state.roundResults.count { it.outcome == RoundOutcome.RECOGNIZED }.toString(),
                    stringResource(R.string.recognized_objects),
                )
                SummaryMetric(
                    state.averageRecognitionMs?.let { timeText(it) }
                        ?: stringResource(R.string.recognition_time_unavailable),
                    stringResource(R.string.average_label),
                )
            }
        state.roundResults.forEachIndexed { index, result ->
            RoundSummaryRow(
                index,
                result,
                displayName,
                onHistory,
                roundNumber = index / state.players.size + 1,
                playerName = if (state.multiplayer) state.players[result.playerIndex] else null,
            )
        }
        if (compact) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(onClick = onReplay, Modifier.weight(1f).heightIn(min = 52.dp)) {
                    Text(stringResource(R.string.play_again))
                }
                OutlinedButton(onClick = onHome, Modifier.weight(1f).heightIn(min = 52.dp)) {
                    Text(stringResource(R.string.home))
                }
            }
        } else {
            Button(onClick = onReplay, Modifier.fillMaxWidth().heightIn(min = 52.dp)) {
                Text(stringResource(R.string.play_again))
            }
            OutlinedButton(onClick = onHighScores, Modifier.fillMaxWidth().heightIn(min = 52.dp)) {
                Text(stringResource(R.string.high_scores))
            }
            OutlinedButton(onClick = onHome, Modifier.fillMaxWidth().heightIn(min = 52.dp)) {
                Text(stringResource(R.string.home))
            }
            CapabilityNote(state.demo, centered = true)
        }
    }
}

@Composable
private fun SummaryMetric(value: String, label: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            value,
            style = MaterialTheme.typography.headlineLarge,
            color = MaterialTheme.colorScheme.primary,
            fontWeight = FontWeight.Bold,
        )
        Text(label, style = MaterialTheme.typography.labelMedium)
    }
}

@Composable
private fun RoundSummaryRow(
    index: Int,
    result: RoundResult,
    displayName: (String) -> String,
    onHistory: (Int) -> Unit,
    roundNumber: Int,
    playerName: String?,
) {
    Surface(
        Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
    ) {
        Row(
            Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                roundNumber.toString(),
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.primary,
            )
            Column(Modifier.weight(1f)) {
                if (playerName != null) Text(playerName, style = MaterialTheme.typography.labelLarge)
                Text(displayName(result.target).replaceFirstChar { it.titlecase() }, fontWeight = FontWeight.Bold)
                Text(
                    stringResource(
                        R.string.round_outcome,
                        outcomeText(result.outcome),
                        timeText(result.elapsedMilliseconds),
                    ),
                    style = MaterialTheme.typography.bodySmall,
                )
            }
            TextButton(onClick = { onHistory(index) }) { Text(stringResource(R.string.history_short)) }
            Text(stringResource(R.string.points_label, result.points), fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun LeaderboardPanel(entries: List<HighScoreEntry>, modifier: Modifier = Modifier) {
    Surface(modifier, shape = RoundedCornerShape(28.dp), color = MaterialTheme.colorScheme.surfaceContainer) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(stringResource(R.string.high_scores), style = MaterialTheme.typography.headlineSmall)
            Text(
                stringResource(R.string.high_score_explanation),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            HighScoreList(entries, compact = true, modifier = Modifier.fillMaxWidth().weight(1f, fill = false))
        }
    }
}

@Composable
internal fun GuessHistoryDialog(
    history: List<GuessAttempt>,
    demo: Boolean,
    running: Boolean,
    onClose: () -> Unit,
    displayName: (String) -> String,
    state: GameState? = null,
) {
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text(stringResource(R.string.guess_history)) },
        text = {
            Column(
                Modifier.fillMaxWidth().heightIn(max = 420.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(stringResource(R.string.history_time_note), style = MaterialTheme.typography.bodySmall)
                if (demo) Text(stringResource(R.string.demo_notice), color = MaterialTheme.colorScheme.primary)
                if (running && state != null) {
                    Text(
                        stringResource(
                            R.string.history_live_budget,
                            timeText(state.roundTimeLeftMs),
                            state.remainingScore,
                        ),
                        fontWeight = FontWeight.Bold,
                    )
                    Text(stringResource(R.string.history_keeps_running), style = MaterialTheme.typography.bodySmall)
                }
                if (history.isEmpty()) Text(stringResource(R.string.no_guess_yet))
                history.forEachIndexed { index, guess ->
                    Row(
                        Modifier.fillMaxWidth().testTag("guess_history_$index"),
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(timeText(guess.elapsedMilliseconds), style = MaterialTheme.typography.titleMedium)
                        Column(Modifier.weight(1f)) {
                            Text(displayName(guess.label), style = MaterialTheme.typography.titleMedium)
                            Text(
                                stringResource(R.string.guess_percentage, (guess.confidence * 100).toInt()),
                                style = MaterialTheme.typography.bodySmall,
                            )
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onClose) { Text(stringResource(R.string.close_history)) } },
    )
}

@Composable
private fun summaryTitle(state: GameState): String =
    stringResource(
        when {
            state.multiplayer -> R.string.summary_title
            state.timedOut -> R.string.time_up
            state.roundResults.lastOrNull()?.outcome == RoundOutcome.OUT_OF_POINTS -> R.string.out_of_points
            else -> R.string.summary_title
        },
    )

@Composable
private fun outcomeText(outcome: RoundOutcome): String =
    stringResource(
        when (outcome) {
            RoundOutcome.RECOGNIZED -> R.string.recognized
            RoundOutcome.WRITING_DETECTED -> R.string.writing_detected
            RoundOutcome.SKIPPED -> R.string.skipped
            RoundOutcome.TIMED_OUT -> R.string.timed_out
            RoundOutcome.OUT_OF_POINTS -> R.string.out_of_points
        },
    )

private fun humanizeLabel(label: String): String = label.replace('_', ' ').replaceFirstChar { it.titlecase() }
