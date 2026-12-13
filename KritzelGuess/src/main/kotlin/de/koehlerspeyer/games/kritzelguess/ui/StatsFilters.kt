/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.FilterList
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import de.koehlerspeyer.games.kritzelguess.R
import de.koehlerspeyer.games.kritzelguess.game.GameFormat
import de.koehlerspeyer.games.kritzelguess.game.ModeFilter
import de.koehlerspeyer.games.kritzelguess.game.StatsFilter
import de.koehlerspeyer.games.kritzelguess.ml.DrawingDifficulty

/**
 * The chosen filters. They live above the phone and tablet layouts, so turning a tablet or resizing a window across the
 * breakpoint keeps them.
 */
@Composable
internal fun rememberStatsFilter(): MutableState<StatsFilter> =
    rememberSaveable(stateSaver = StatsFilterSaver) { mutableStateOf(StatsFilter()) }

private val StatsFilterSaver =
    listSaver<StatsFilter, String>(
        save = { listOf(it.mode.name, it.format?.name.orEmpty(), it.difficulty?.name.orEmpty()) },
        restore = { (mode, format, difficulty) ->
            StatsFilter(
                mode = ModeFilter.valueOf(mode),
                format = GameFormat.entries.firstOrNull { it.name == format },
                difficulty = DrawingDifficulty.entries.firstOrNull { it.name == difficulty },
            )
        },
    )

/** The filters chip, mustard while a filter narrows the numbers, and the narrowed choices beside it. */
@Composable
internal fun FilterBar(filter: StatsFilter, onOpen: () -> Unit) {
    val choices =
        listOfNotNull(
                filter.mode.takeIf { it != ModeFilter.ALL }?.label,
                filter.format?.label,
                filter.difficulty?.label,
            )
            .map { stringResource(it) }
    val isActive = choices.isNotEmpty()
    // The choices move below the chip when they do not fit beside it.
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        AssistChip(
            onClick = onOpen,
            label = { Text(stringResource(R.string.stats_filters)) },
            modifier = Modifier.testTag("stats_filters"),
            leadingIcon = {
                Icon(Icons.Rounded.FilterList, contentDescription = null, Modifier.size(AssistChipDefaults.IconSize))
            },
            colors =
                AssistChipDefaults.assistChipColors(
                    containerColor = if (isActive) MaterialTheme.colorScheme.secondaryContainer else Color.Transparent,
                ),
        )
        if (isActive) {
            Text(
                text = choices.joinToString(separator = " · "),
                modifier = Modifier.testTag("stats_filter_summary"),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** The three filters as chips. A choice applies at once; the note says where mixed-difficulty games count. */
@Composable
internal fun FilterDialog(filter: StatsFilter, onFilter: (StatsFilter) -> Unit, onDismiss: () -> Unit) {
    DoodleDialog(
        title = stringResource(R.string.stats_filters),
        onDismiss = onDismiss,
        parts =
            DialogParts(
                buttons = {
                    DialogCloseButton(
                        stringResource(R.string.close),
                        onDismiss,
                        Modifier.testTag("stats_filters_close"),
                    )
                },
            ),
    ) {
        FilterChoices(filter, onFilter)
    }
}

/** The filters' chips and the note on mixed-difficulty games, as the filters dialog shows them. */
@Composable
internal fun FilterChoices(filter: StatsFilter, onFilter: (StatsFilter) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        FilterChips(
            label = R.string.stats_players,
            options = ModeFilter.entries.map { it to it.label },
            selected = filter.mode,
            tag = "stats_mode",
        ) {
            onFilter(filter.copy(mode = it))
        }
        FilterChips(
            label = R.string.stats_game,
            options = listOf(null to R.string.stats_all) + GameFormat.entries.map { it to it.label },
            selected = filter.format,
            tag = "stats_format",
        ) {
            onFilter(filter.copy(format = it))
        }
        FilterChips(
            label = R.string.stats_difficulty,
            options = listOf(null to R.string.stats_all) + DrawingDifficulty.entries.map { it to it.label },
            selected = filter.difficulty,
            tag = "stats_difficulty",
        ) {
            onFilter(filter.copy(difficulty = it))
        }
        Text(
            text = stringResource(R.string.stats_mixed_note),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun <T> FilterChips(
    @StringRes label: Int,
    options: List<Pair<T, Int>>,
    selected: T,
    tag: String,
    onSelect: (T) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(stringResource(label), style = MaterialTheme.typography.labelLarge)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            options.forEach { (value, text) ->
                FilterChip(
                    selected = value == selected,
                    onClick = { onSelect(value) },
                    label = { ChipName(stringResource(text)) },
                    modifier = Modifier.testTag("${tag}_${value?.run { toString().lowercase() } ?: "all"}"),
                )
            }
        }
    }
}

private val ModeFilter.label: Int
    get() =
        when (this) {
            ModeFilter.ALL -> R.string.stats_all
            ModeFilter.SOLO -> R.string.stats_solo
            ModeFilter.MULTIPLAYER -> R.string.stats_multiplayer
        }

private val GameFormat.label: Int
    get() =
        when (this) {
            GameFormat.POINTS_CHALLENGE -> R.string.points_challenge
            GameFormat.ALL_YOU_CAN_DRAW -> R.string.all_you_can_draw
        }

internal val DrawingDifficulty.label: Int
    get() =
        when (this) {
            DrawingDifficulty.EASY -> R.string.mode_easy
            DrawingDifficulty.MEDIUM -> R.string.mode_medium
            DrawingDifficulty.HARD -> R.string.mode_difficult
        }

// A chip's name, which shrinks as far as small labels where a long word such as German "Punktechallenge" would not
// fit the chip at larger text sizes, rather than break in two. A name longer than the chip still wraps between words.
@Composable
private fun ChipName(name: String) {
    BoxWithConstraints {
        Text(
            text = name,
            style =
                wordFittingStyle(
                    text = name,
                    style = LocalTextStyle.current,
                    width = maxWidth,
                    smallest = MaterialTheme.typography.labelSmall.fontSize,
                ),
        )
    }
}
