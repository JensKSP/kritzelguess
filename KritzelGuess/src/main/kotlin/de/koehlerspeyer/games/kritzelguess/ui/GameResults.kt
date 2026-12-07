/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui

import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.History
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalTextStyle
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.Hyphens
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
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
                // A small margin keeps four players' results on one screen above a three-button navigation bar.
                FillingScrollColumn(
                    Modifier.weight(SUMMARY_PANEL_WEIGHT).fillMaxHeight(),
                    contentPadding = PaddingValues(vertical = 12.dp),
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
                LeaderboardPanel(
                    highScores,
                    leaderboardExplanation(state),
                    Modifier.weight(1f).padding(vertical = 24.dp),
                )
            }
        } else {
            // Phones get one centred page; scrolling remains only as a fallback.
            FillingScrollColumn(
                Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 24.dp, vertical = 12.dp),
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
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(
            stringResource(if (state.isAllYouCanDraw) R.string.all_you_can_draw else R.string.summary_caption),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary,
        )
        Text(stringResource(R.string.summary_title), style = MaterialTheme.typography.headlineLarge)
        SessionResults(state, historyActions)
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
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(onClick = navigation.onHighScores, Modifier.weight(1f).heightIn(min = 52.dp)) {
                    Text(stringResource(R.string.high_scores))
                }
                OutlinedButton(onClick = navigation.onHome, Modifier.weight(1f).heightIn(min = 52.dp)) {
                    Text(stringResource(R.string.home))
                }
            }
            DemoNotice(state.isDemo, centered = true)
        }
    }
}

@Composable
private fun SessionResults(state: GameState, historyActions: HistoryActions) {
    if (state.isAllYouCanDraw) {
        Text(
            stringResource(R.string.streak_score, state.totalScore),
            style = MaterialTheme.typography.headlineMedium,
        )
        val index = state.roundResults.lastIndex
        RoundSummaryRow(index = index, result = state.roundResults[index], historyActions = historyActions)
    } else if (state.isMultiplayer) {
        PlayerScores(state, historyActions)
    } else {
        SummaryStatistics(state)
        state.roundResults.forEachIndexed { index, result ->
            RoundSummaryRow(index = index, result = result, historyActions = historyActions)
        }
    }
}

@Composable
private fun SummaryMetric(value: String, label: String, modifier: Modifier) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = value,
            style = MaterialTheme.typography.headlineLarge,
            color = MaterialTheme.colorScheme.primary,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
        )
        // Each label owns a third of the width; long compounds such as German ones break by syllable.
        Text(
            label,
            style = MaterialTheme.typography.labelSmall.copy(hyphens = Hyphens.Auto, lineBreak = LineBreak.Heading),
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun RoundSummaryRow(index: Int, result: RoundResult, historyActions: HistoryActions) {
    val shape = RoundedCornerShape(16.dp)
    // The whole row opens the guess history, which leaves the object's name the full middle width.
    Surface(
        modifier =
            Modifier.fillMaxWidth().clip(shape).clickable(onClickLabel = stringResource(R.string.guess_history)) {
                historyActions.onHistory(index)
            },
        shape = shape,
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = inkBorder(1.5.dp),
    ) {
        Row(
            Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                (index + 1).toString(),
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.primary,
            )
            Column(Modifier.weight(1f)) {
                Text(
                    text = historyActions.displayName(result.target).replaceFirstChar { it.titlecase() },
                    fontWeight = FontWeight.Bold,
                    style = LocalTextStyle.current.copy(hyphens = Hyphens.Auto),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text =
                        stringResource(
                            R.string.round_outcome,
                            outcomeText(result.outcome),
                            timeText(result.elapsedMilliseconds),
                        ),
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Text(stringResource(R.string.points_label, result.points), fontWeight = FontWeight.Bold, maxLines = 1)
            Icon(
                imageVector = Icons.Rounded.History,
                contentDescription = null,
                modifier = Modifier.size(20.dp),
                tint = MaterialTheme.colorScheme.primary,
            )
        }
    }
}

@Composable
private fun LeaderboardPanel(entries: List<HighScoreEntry>, explanation: String, modifier: Modifier = Modifier) {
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
                    explanation,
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
                        if (state.isAllYouCanDraw) {
                            timeText(state.roundTimeLeftMs)
                        } else {
                            stringResource(
                                R.string.history_live_budget,
                                timeText(state.roundTimeLeftMs),
                                state.remainingScore,
                            )
                        },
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

@Composable internal fun humanizeLabel(label: String): String = doodleName(label)

@Composable
private fun SummaryStatistics(state: GameState) {
    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.Top,
    ) {
        SummaryMetric(
            value = state.totalScore.toString(),
            label = stringResource(R.string.total_points),
            modifier = Modifier.weight(1f),
        )
        SummaryMetric(
            value = state.roundResults.count { it.outcome == RoundOutcome.RECOGNIZED }.toString(),
            label = stringResource(R.string.recognized_objects),
            modifier = Modifier.weight(1f),
        )
        SummaryMetric(
            value =
                state.averageRecognitionMs?.let { timeText(it) }
                    ?: stringResource(R.string.recognition_time_unavailable),
            label = stringResource(R.string.average_label),
            modifier = Modifier.weight(1f),
        )
    }
}
