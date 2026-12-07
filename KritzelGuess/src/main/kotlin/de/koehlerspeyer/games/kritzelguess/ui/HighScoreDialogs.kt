/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.window.DialogProperties
import de.koehlerspeyer.games.kritzelguess.R
import de.koehlerspeyer.games.kritzelguess.data.HighScoreEntry
import de.koehlerspeyer.games.kritzelguess.game.GameState

@Composable
internal fun leaderboardExplanation(state: GameState): String =
    if (state.isAllYouCanDraw) {
        stringResource(R.string.streak_leaderboard, modelDifficultyName(state.selectedModel))
    } else {
        stringResource(R.string.high_score_explanation)
    }

/** Shows the leaderboard; [twoColumns] splits it into ranks 1–5 and 6–10 so wide screens need no scrolling. */
@Composable
internal fun HighScoresDialog(
    entries: List<HighScoreEntry>,
    legacyEntries: List<HighScoreEntry>,
    twoColumns: Boolean,
    explanation: String = stringResource(R.string.high_score_explanation),
    onClose: () -> Unit,
) {
    var isShowLegacy by rememberSaveable { mutableStateOf(false) }
    val displayedExplanation = if (isShowLegacy) stringResource(R.string.legacy_score_explanation) else explanation
    val displayedEntries = if (isShowLegacy) legacyEntries else entries
    AlertDialog(
        onDismissRequest = onClose,
        modifier = if (twoColumns) Modifier.width(800.dp) else Modifier,
        properties = DialogProperties(usePlatformDefaultWidth = !twoColumns),
        title = { Text(stringResource(R.string.high_scores)) },
        text = {
            Column(
                Modifier.fillMaxWidth().heightIn(max = 520.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (legacyEntries.isNotEmpty()) {
                    ScoreTableSelector(isShowLegacy) { isShowLegacy = it }
                }
                Text(
                    displayedExplanation,
                    style = MaterialTheme.typography.bodySmall,
                )
                if (twoColumns && displayedEntries.isNotEmpty()) {
                    WideHighScoreList(displayedEntries, Modifier.fillMaxWidth().weight(1f, fill = false))
                } else {
                    HighScoreList(
                        displayedEntries,
                        compact = false,
                        modifier = Modifier.fillMaxWidth().weight(1f),
                    )
                }
            }
        },
        confirmButton = { TextButton(onClick = onClose) { Text(stringResource(R.string.close)) } },
    )
}

@Composable
private fun WideHighScoreList(entries: List<HighScoreEntry>, modifier: Modifier) {
    val half = (entries.size + 1) / 2
    Row(
        modifier,
        horizontalArrangement = Arrangement.spacedBy(32.dp),
    ) {
        entries.chunked(half).forEachIndexed { column, chunk ->
            HighScoreList(
                entries = chunk,
                compact = false,
                firstRank = column * half + 1,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
internal fun HighScoreList(
    entries: List<HighScoreEntry>,
    compact: Boolean,
    modifier: Modifier = Modifier,
    firstRank: Int = 1,
) {
    Column(
        modifier.verticalScroll(rememberScrollState()),
        // Ten entries with details fit a phone dialog without scrolling; the scroll is a fallback.
        verticalArrangement = Arrangement.spacedBy(if (compact) 5.dp else 7.dp),
    ) {
        if (entries.isEmpty()) Text(stringResource(R.string.no_scores_yet))
        entries.forEachIndexed { index, entry ->
            val rank = firstRank + index
            Row(
                Modifier.fillMaxWidth().testTag("high_score_${rank - 1}"),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text("$rank.", Modifier.widthIn(min = 28.dp), fontWeight = FontWeight.Bold)
                Column(Modifier.weight(1f)) {
                    Text(entry.name, fontWeight = FontWeight.Bold, maxLines = 1)
                    if (!compact && entry.details.isNotBlank()) {
                        Text(
                            localizedScoreDetails(entry.details),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                Text(
                    entry.score.toString(),
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        }
    }
}

@Composable
private fun ScoreTableSelector(isShowLegacy: Boolean, onLegacy: (Boolean) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        FilterChip(
            selected = !isShowLegacy,
            onClick = { onLegacy(false) },
            label = {
                Text(stringResource(R.string.current_scores))
            },
        )
        FilterChip(
            selected = isShowLegacy,
            onClick = { onLegacy(true) },
            label = {
                Text(stringResource(R.string.previous_scores))
            },
        )
    }
}
