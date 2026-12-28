/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import de.koehlerspeyer.games.kritzelguess.R
import de.koehlerspeyer.games.kritzelguess.data.HighScoreEntry
import de.koehlerspeyer.games.kritzelguess.data.HighScoreRepository
import de.koehlerspeyer.games.kritzelguess.game.GameFormat
import de.koehlerspeyer.games.kritzelguess.game.GameMode
import de.koehlerspeyer.games.kritzelguess.game.GameState

@Composable
internal fun leaderboardExplanation(state: GameState): String =
    if (state.isAllYouCanDraw) {
        stringResource(R.string.streak_leaderboard, modelDifficultyName(state.selectedModel))
    } else {
        stringResource(R.string.high_score_explanation)
    }

/** Lets the player switch between the scores of both games. */
internal data class ScoreFormats(
    /** A game that is loading starts in the format that was chosen for it. */
    val isEnabled: Boolean,
    val onFormat: (GameFormat) -> Unit,
)

/**
 * Wide windows show ranks 1–5 and 6–10 side by side. With [formats] the player can switch between the scores of the
 * Points challenge and All you can draw.
 */
@Composable
internal fun HighScoresDialog(
    entries: List<HighScoreEntry>,
    legacyEntries: List<HighScoreEntry>,
    streakMode: GameMode? = null,
    formats: ScoreFormats? = null,
    onClose: () -> Unit,
) {
    // The other game starts with its current scores.
    var isShowLegacy by rememberSaveable(streakMode) { mutableStateOf(false) }
    var selected by rememberSaveable(streakMode) { mutableStateOf(streakMode) }
    val context = LocalContext.current
    val displayedEntries =
        when {
            isShowLegacy -> legacyEntries
            selected == streakMode -> entries
            else -> remember(selected) { HighScoreRepository(context, selected?.fixedModel).load() }
        }
    val trophy: @Composable () -> Unit = { DialogIcon(Icons.Rounded.EmojiEvents) }
    val window = LocalWindowInfo.current.containerDpSize
    val isWide = window.isWideDialogWindow
    val isShort = !isWide && window.height < 840.dp
    DoodleDialog(
        title = stringResource(R.string.high_scores),
        onDismiss = onClose,
        parts =
            DialogParts(
                icon = trophy.takeUnless { isShort },
                buttons = { DialogCloseButton(stringResource(R.string.close), onClose) },
                maxWidth = if (isWide) 800.dp else DialogWidth,
            ),
    ) {
        if (formats != null) ScoreFormatChips(streakMode, formats)
        if (legacyEntries.isNotEmpty()) {
            ScoreTableSelector(isShowLegacy) { isShowLegacy = it }
        }
        ScoreTableNote(selected, isShowLegacy) { selected = it }
        ScoreRows(displayedEntries, isWide, isShort)
    }
}

@Composable
private fun ScoreFormatChips(streakMode: GameMode?, formats: ScoreFormats) {
    val shown = if (streakMode == null) GameFormat.POINTS_CHALLENGE else GameFormat.ALL_YOU_CAN_DRAW
    FormatChips(shown, isEnabled = formats.isEnabled, onFormat = formats.onFormat)
}

// All you can draw keeps one table for each difficulty. The Points challenge has one for all.
@Composable
private fun ScoreTableNote(mode: GameMode?, isShowLegacy: Boolean, onMode: (GameMode) -> Unit) {
    if (mode != null) {
        DifficultySelector(GameFormat.ALL_YOU_CAN_DRAW, mode, onMode)
    } else {
        val text = if (isShowLegacy) R.string.legacy_score_explanation else R.string.high_score_explanation
        Text(stringResource(text), style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
private fun ScoreRows(displayedEntries: List<HighScoreEntry>, isWide: Boolean, isShort: Boolean) {
    if (isWide && displayedEntries.isNotEmpty()) {
        WideHighScoreList(displayedEntries, Modifier.fillMaxWidth())
    } else {
        HighScoreList(
            entries = displayedEntries,
            compact = false,
            modifier = Modifier.fillMaxWidth(),
            gap = if (isShort) 2.dp else 7.dp,
        )
    }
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
    gap: Dp = if (compact) 5.dp else 7.dp,
) {
    Column(
        modifier,
        verticalArrangement = Arrangement.spacedBy(gap),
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
