/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import de.koehlerspeyer.games.kritzelguess.R
import de.koehlerspeyer.games.kritzelguess.data.HighScoreEntry
import de.koehlerspeyer.games.kritzelguess.game.GameState
import de.koehlerspeyer.games.kritzelguess.game.GuessAttempt
import de.koehlerspeyer.games.kritzelguess.game.RoundOutcome
import de.koehlerspeyer.games.kritzelguess.game.RoundResult
import de.koehlerspeyer.games.kritzelguess.ui.theme.LocalDoodlePalette

private const val SUMMARY_PANEL_WEIGHT = 1.7f

@Composable
internal fun GameSummaryContent(
    state: GameState,
    highScores: List<HighScoreEntry>,
    displayName: (String) -> String,
    navigation: ResultsNavigation,
) {
    var historyRound by rememberSaveable { mutableStateOf<Int?>(null) }
    historyRound?.let { index ->
        GuessHistoryDialog(
            history = state.roundResults[index].guessHistory,
            isDemo = state.isDemo,
            onClose = { historyRound = null },
            displayName = displayName,
        )
    }
    BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        val isExpanded = maxWidth >= 900.dp && maxHeight >= 600.dp && maxWidth > maxHeight
        if (isExpanded) {
            // Results and leaderboard share one centre line instead of hanging from the top edge.
            Row(
                Modifier.widthIn(max = 1600.dp).fillMaxHeight().padding(horizontal = 32.dp),
                horizontalArrangement = Arrangement.spacedBy(32.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                FillingScrollColumn(
                    Modifier.weight(SUMMARY_PANEL_WEIGHT).fillMaxHeight(),
                    contentPadding = PaddingValues(vertical = 24.dp),
                ) {
                    SummaryPanel(
                        state = state,
                        compact = true,
                        modifier = Modifier.fillMaxWidth(),
                        navigation = navigation,
                        historyActions =
                            HistoryActions(
                                displayName = displayName,
                                onHistory = { historyRound = it },
                            ),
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
                    state = state,
                    compact = false,
                    modifier = Modifier.widthIn(max = 680.dp).fillMaxWidth(),
                    navigation = navigation,
                    historyActions =
                        HistoryActions(
                            displayName = displayName,
                            onHistory = { historyRound = it },
                        ),
                )
            }
        }
    }
}

@Composable
private fun SummaryPanel(
    state: GameState,
    compact: Boolean,
    modifier: Modifier = Modifier,
    navigation: ResultsNavigation,
    historyActions: HistoryActions,
) {
    val shadow = LocalDoodlePalette.current.shadow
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
        Text(stringResource(R.string.summary_title), style = MaterialTheme.typography.headlineLarge)
        SummaryStatistics(state)
        state.roundResults.forEachIndexed { index, result ->
            RoundSummaryRow(
                index = index,
                result = result,
                roundNumber = index / state.players.size + 1,
                playerName = if (state.isMultiplayer) state.players[result.playerIndex] else null,
                historyActions = historyActions,
            )
        }
        if (compact) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(
                    onClick = navigation.onReplay,
                    modifier = Modifier.weight(1f).heightIn(min = 52.dp).comicShadow(ButtonDefaults.shape, shadow),
                    border = inkBorder(),
                ) {
                    Text(stringResource(R.string.play_again))
                }
                OutlinedButton(onClick = navigation.onHome, Modifier.weight(1f).heightIn(min = 52.dp)) {
                    Text(stringResource(R.string.home))
                }
            }
        } else {
            Button(
                onClick = navigation.onReplay,
                modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp).comicShadow(ButtonDefaults.shape, shadow),
                border = inkBorder(),
            ) {
                Text(stringResource(R.string.play_again))
            }
            OutlinedButton(onClick = navigation.onHighScores, Modifier.fillMaxWidth().heightIn(min = 52.dp)) {
                Text(stringResource(R.string.high_scores))
            }
            OutlinedButton(onClick = navigation.onHome, Modifier.fillMaxWidth().heightIn(min = 52.dp)) {
                Text(stringResource(R.string.home))
            }
            CapabilityNote(state.isDemo, centered = true)
        }
    }
}

@Composable
private fun SummaryMetric(value: String, label: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = value,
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
    roundNumber: Int,
    playerName: String?,
    historyActions: HistoryActions,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = inkBorder(1.5.dp),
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
                Text(
                    historyActions.displayName(result.target).replaceFirstChar { it.titlecase() },
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    stringResource(
                        R.string.round_outcome,
                        outcomeText(result.outcome),
                        timeText(result.elapsedMilliseconds),
                    ),
                    style = MaterialTheme.typography.bodySmall,
                )
            }
            TextButton(onClick = { historyActions.onHistory(index) }) { Text(stringResource(R.string.history_short)) }
            Text(stringResource(R.string.points_label, result.points), fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun LeaderboardPanel(entries: List<HighScoreEntry>, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(26.dp)
    Surface(
        modifier = modifier.comicShadow(shape, LocalDoodlePalette.current.shadow, 6.dp),
        shape = shape,
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = inkBorder(),
    ) {
        Column {
            RautenBand()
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
}

@Composable
internal fun GuessHistoryDialog(
    history: List<GuessAttempt>,
    isDemo: Boolean,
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
                if (isDemo) Text(stringResource(R.string.demo_notice), color = MaterialTheme.colorScheme.primary)
                if (state != null && state.isDrawingEnabled) {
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
                                stringResource(
                                    R.string.guess_percentage,
                                    (guess.confidence * CONFIDENCE_PERCENT_SCALE).toInt(),
                                ),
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
internal fun outcomeText(outcome: RoundOutcome): String =
    stringResource(
        when (outcome) {
            RoundOutcome.RECOGNIZED -> R.string.recognized
            RoundOutcome.WRITING_DETECTED -> R.string.writing_detected
            RoundOutcome.SKIPPED -> R.string.skipped
            RoundOutcome.TIMED_OUT -> R.string.timed_out
        },
    )

internal fun humanizeLabel(label: String): String =
    label.replace(oldChar = '_', newChar = ' ').replaceFirstChar { it.titlecase() }

@Composable
private fun SummaryStatistics(state: GameState) {
    if (state.isMultiplayer) {
        PlayerScores(state)
    } else {
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SummaryMetric(value = state.totalScore.toString(), label = stringResource(R.string.total_points))
            SummaryMetric(
                value = state.roundResults.count { it.outcome == RoundOutcome.RECOGNIZED }.toString(),
                label = stringResource(R.string.recognized_objects),
            )
            SummaryMetric(
                value =
                    state.averageRecognitionMs?.let { timeText(it) }
                        ?: stringResource(R.string.recognition_time_unavailable),
                label = stringResource(R.string.average_label),
            )
        }
    }
}
