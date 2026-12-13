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
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.FilterList
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import de.koehlerspeyer.games.kritzelguess.R
import de.koehlerspeyer.games.kritzelguess.game.EVERY_STATS_FILTER
import de.koehlerspeyer.games.kritzelguess.game.GameFormat
import de.koehlerspeyer.games.kritzelguess.game.ModeFilter
import de.koehlerspeyer.games.kritzelguess.game.PlayerStats
import de.koehlerspeyer.games.kritzelguess.game.StatsFilter
import de.koehlerspeyer.games.kritzelguess.game.StatsSummary
import de.koehlerspeyer.games.kritzelguess.game.summary
import de.koehlerspeyer.games.kritzelguess.ml.DrawingDifficulty
import java.text.NumberFormat
import java.util.Locale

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

/**
 * Player 1's statistics, narrowed by who played, the game and the difficulty. Wins appear only where multiplayer games
 * count, perfect games only where solo Points challenge games count, scores and streaks only for their own game. The
 * filters wait behind one chip that names the narrowed ones, so the numbers fit a phone.
 */
@Composable
internal fun StatisticsPanel(
    stats: PlayerStats,
    summaries: FilterSummaries,
    filter: StatsFilter,
    onFilter: (StatsFilter) -> Unit,
    modifier: Modifier = Modifier,
) {
    var isFiltering by rememberSaveable { mutableStateOf(false) }
    val summary = remember(stats, filter) { stats.summary(filter) }
    BoxWithConstraints(modifier.fillMaxWidth()) {
        val columns = if (maxWidth >= LARGE_MIN_WIDTH) LARGE_STAT_COLUMNS else PHONE_STAT_COLUMNS
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            FilterBar(filter, onOpen = { isFiltering = true })
            if (summary.isEmpty) {
                Text(
                    text = stringResource(R.string.stats_empty),
                    modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp).testTag("stats_empty"),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
            } else {
                StatList(
                    summary = summary,
                    filter = filter,
                    columns = columns,
                    minCellWidth = rememberStatCellWidth(summaries),
                )
                RecognitionTimesTable(summary.times)
            }
        }
    }
    if (isFiltering) FilterDialog(filter = filter, onFilter = onFilter, onDismiss = { isFiltering = false })
}

private val LARGE_MIN_WIDTH = 600.dp

/**
 * The summaries of [stats] under every filter, which size the statistics grid. Worked out only once the statistics show
 * numbers, and kept while the profile is open, also while another tab shows, until the history changes.
 */
@Stable
internal class FilterSummaries(private val stats: PlayerStats) {
    val all: List<StatsSummary> by lazy { EVERY_STATS_FILTER.map { stats.summary(it) } }
}

private const val PHONE_STAT_COLUMNS = 2
private const val LARGE_STAT_COLUMNS = 4

// The filters chip, mustard while a filter narrows the numbers, and the narrowed choices beside it.
@Composable
private fun FilterBar(filter: StatsFilter, onOpen: () -> Unit) {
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

// The three filters as chips. A choice applies at once; the note says where mixed-difficulty games count.
@Composable
private fun FilterDialog(filter: StatsFilter, onFilter: (StatsFilter) -> Unit, onDismiss: () -> Unit) {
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
                    label = { Text(stringResource(text)) },
                    modifier = Modifier.testTag("${tag}_${value?.run { toString().lowercase() } ?: "all"}"),
                )
            }
        }
    }
}

// The numbers: what was played and recognized, then what was not recognized.
@Composable
private fun StatList(summary: StatsSummary, filter: StatsFilter, columns: Int, minCellWidth: Dp) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        EvenGrid(items = summary.tiles(filter), columns = columns, minCellWidth = minCellWidth) { tile, cell ->
            StatLine(tile, cell)
        }
        HorizontalDivider(Modifier.padding(top = 4.dp), color = MaterialTheme.colorScheme.outlineVariant)
        Text(
            text = stringResource(R.string.stats_not_recognized),
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.primary,
        )
        EvenGrid(items = summary.missTiles(), columns = columns, minCellWidth = minCellWidth) { tile, cell ->
            StatLine(tile, cell)
        }
        HorizontalDivider(Modifier.padding(top = 4.dp), color = MaterialTheme.colorScheme.outlineVariant)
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

/** One number of the statistics; [value] is null while no game feeds it. */
private data class StatTile(@param:StringRes val label: Int, val value: StatValue?, val tag: String)

private sealed interface StatValue {
    data class Count(val value: Int) : StatValue

    data class Share(val value: Double) : StatValue

    data class Decimal(val value: Double) : StatValue

    fun text(formats: StatFormats): String =
        when (this) {
            is Count -> formats.count(value)
            is Share -> formats.share(value)
            is Decimal -> formats.decimal(value)
        }
}

private fun StatsSummary.tiles(filter: StatsFilter): List<StatTile> {
    val hasMultiplayer = filter.mode != ModeFilter.SOLO
    val hasSoloChallenge = filter.mode != ModeFilter.MULTIPLAYER && filter.format != GameFormat.ALL_YOU_CAN_DRAW
    return listOfNotNull(
        StatTile(R.string.stats_games_finished, StatValue.Count(finishedGames), "games"),
        StatTile(R.string.stats_rounds, StatValue.Count(rounds), "rounds"),
        StatTile(R.string.stats_recognized, StatValue.Count(recognized), "recognized"),
        StatTile(R.string.stats_success_rate, successRate?.let { StatValue.Share(it) }, "success"),
        StatTile(R.string.stats_wins, StatValue.Count(wins), "wins").takeIf { hasMultiplayer },
        StatTile(R.string.stats_perfect_games, StatValue.Count(perfectGames), "perfect").takeIf { hasSoloChallenge },
        StatTile(R.string.stats_best_score, bestScore?.let { StatValue.Count(it) }, "best_score").takeIf {
            filter.format != GameFormat.ALL_YOU_CAN_DRAW
        },
        StatTile(R.string.stats_average_score, averageScore?.let { StatValue.Count(it) }, "average_score").takeIf {
            filter.format != GameFormat.ALL_YOU_CAN_DRAW
        },
        StatTile(R.string.stats_best_streak, bestStreak?.let { StatValue.Count(it) }, "best_streak").takeIf {
            filter.format != GameFormat.POINTS_CHALLENGE
        },
        StatTile(R.string.stats_recognized_per_game, recognizedPerGame?.let { StatValue.Decimal(it) }, "per_game"),
        StatTile(R.string.stats_games_ended_early, StatValue.Count(endedEarly), "ended_early"),
    )
}

private fun StatsSummary.missTiles(): List<StatTile> =
    listOf(
        StatTile(R.string.timed_out, StatValue.Count(timedOut), "timed_out"),
        StatTile(R.string.skipped, StatValue.Count(skipped), "skipped"),
        StatTile(R.string.writing_detected, StatValue.Count(writingDetected), "writing"),
        StatTile(R.string.stats_left_early, StatValue.Count(leftEarly), "left_early"),
    )

// Fewer columns when a line would break a word of a label. Every statistic counts with its widest value under any
// filter, also those the filter hides, so switching filters never changes the columns. Each needs room for that value
// at its real size, at least that of a few digits, beside the longest word of its label, so neither a long history nor
// large text squeezes the label. Worked out once per history, language and text size for both grids.
@Composable
private fun rememberStatCellWidth(summaries: FilterSummaries): Dp {
    val formats = rememberStatFormats()
    val every = remember(summaries) { summaries.all.map { it.tiles(StatsFilter()) + it.missTiles() } }
    val values = remember(every, formats) { every.map { tiles -> tiles.map { it.value?.text(formats) ?: NO_VALUE } } }
    val unique = remember(values) { values.flatten().distinct() }
    val words = wordWidths(every.first().map { stringResource(it.label) }, MaterialTheme.typography.bodySmall)
    val widths = lineWidths(unique, MaterialTheme.typography.titleMedium)
    val sample = widestLine(SAMPLES.map { it.text(formats) }, MaterialTheme.typography.titleMedium)
    val text = STAT_TEXT_WIDTH * LocalDensity.current.fontScale
    return remember(values, widths, words, sample, text) {
        val byText = unique.zip(widths).toMap()
        words.indices.maxOf { index ->
            val value = maxOf(a = values.maxOf { byText.getValue(it[index]) }, b = sample)
            value + STAT_GAP + maxOf(a = text, b = words[index]) + STAT_ROUNDING
        }
    }
}

private val SAMPLES = listOf(StatValue.Count(9_999), StatValue.Share(1.0), StatValue.Decimal(99.9))
private val STAT_GAP = 8.dp
private val STAT_ROUNDING = 1.dp
private val STAT_TEXT_WIDTH = 72.dp

@Composable
private fun StatLine(tile: StatTile, modifier: Modifier) {
    val formats = rememberStatFormats()
    val value = tile.value?.text(formats) ?: NO_VALUE
    Row(
        modifier.semantics(mergeDescendants = true) {}.testTag("stat_${tile.tag}"),
        horizontalArrangement = Arrangement.spacedBy(STAT_GAP),
    ) {
        Text(
            text = value,
            modifier = Modifier.alignByBaseline().testTag("stat_value"),
            style = MaterialTheme.typography.titleMedium,
        )
        Text(
            text = stringResource(tile.label),
            modifier = Modifier.weight(1f).alignByBaseline(),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

private const val NO_VALUE = "–"

/** Numbers in the app language: grouped counts, whole percents and one decimal. */
@Stable
internal class StatFormats(locale: Locale) {
    private val counts = NumberFormat.getIntegerInstance(locale)
    private val shares = NumberFormat.getPercentInstance(locale)
    private val decimals =
        NumberFormat.getNumberInstance(locale).apply {
            minimumFractionDigits = 1
            maximumFractionDigits = 1
        }

    fun count(value: Int): String = counts.format(value)

    fun share(value: Double): String = shares.format(value)

    fun decimal(value: Double): String = decimals.format(value)
}

@Composable
internal fun rememberStatFormats(): StatFormats {
    val locale = LocalConfiguration.current.locales[0]
    return remember(locale) { StatFormats(locale) }
}
