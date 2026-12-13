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
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Constraints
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
import java.text.NumberFormat
import java.util.Locale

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
        val width = maxWidth
        val most = if (width >= LARGE_MIN_WIDTH) LARGE_STAT_COLUMNS else PHONE_STAT_COLUMNS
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
                val widths = rememberStatWidths(summaries)
                val columns = fittingColumns(most = most, width = width, lists = widths.lists)
                StatList(summary = summary, filter = filter, columns = columns, width = width, cells = widths.cells)
                RecognitionTimesTable(summary.times)
            }
        }
    }
    if (isFiltering) FilterDialog(filter = filter, onFilter = onFilter, onDismiss = { isFiltering = false })
}

private val LARGE_MIN_WIDTH = 600.dp

/**
 * The summaries of [stats] under every filter and the widths they give the statistics grid. Worked out only once the
 * statistics show numbers, and kept while the profile is open, also while another tab or an empty filter shows, until
 * the history changes.
 */
@Stable
internal class FilterSummaries(private val stats: PlayerStats) {
    val all: List<StatsSummary> by lazy { EVERY_STATS_FILTER.map { stats.summary(it) } }
    private var measured: Pair<Any, StatWidths>? = null

    /** The widths [measure] works out for [inputs], what it measures with, kept until those change. */
    fun widths(inputs: Any, measure: () -> StatWidths): StatWidths =
        measured?.takeIf { it.first == inputs }?.second ?: measure().also { measured = inputs to it }
}

private const val PHONE_STAT_COLUMNS = 2
private const val LARGE_STAT_COLUMNS = 4

// The numbers: what was played and recognized, then what was not recognized.
@Composable
private fun StatList(
    summary: StatsSummary,
    filter: StatsFilter,
    columns: Int,
    width: Dp,
    cells: Map<String, CellWidths>,
) {
    val grid: @Composable (List<StatTile>) -> Unit = { tiles ->
        StatGrid(items = tiles, columns = columns, width = width, widths = { cells.getValue(it.tag) }) { tile, stacked
            ->
            StatLine(tile, stacked)
        }
    }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        grid(summary.tiles(filter))
        HorizontalDivider(Modifier.padding(top = 4.dp), color = MaterialTheme.colorScheme.outlineVariant)
        Text(
            text = stringResource(R.string.stats_not_recognized),
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.primary,
        )
        grid(summary.missTiles())
        HorizontalDivider(Modifier.padding(top = 4.dp), color = MaterialTheme.colorScheme.outlineVariant)
    }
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

// The least widths of every statistic by its tag, beside and under its value, and of each list of statistics a filter
// shows, and the misses: the grids take as many columns as every such list fits, so switching filters never changes
// the columns. Each statistic counts with its widest value under any filter, also those the filter hides, at its real
// size and at least that of a few digits, and the longest word of its label, so no word breaks. Measured once per
// history, language and text size, also across tab switches.
@Composable
private fun rememberStatWidths(summaries: FilterSummaries): StatWidths {
    val formats = rememberStatFormats()
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val locale = LocalConfiguration.current.locales[0]
    val tiles = remember(summaries) { summaries.all.first().let { it.tiles(StatsFilter()) + it.missTiles() } }
    val labels = tiles.map { stringResource(it.label) }
    val valueStyle = MaterialTheme.typography.titleMedium
    val labelStyle = MaterialTheme.typography.bodySmall
    return summaries.widths(inputs = listOf(density, locale, labels, valueStyle, labelStyle)) {
        fun pixels(text: String, style: TextStyle): Int =
            measurer.measure(text = text, style = style, softWrap = false).size.width
        fun width(text: String, style: TextStyle): Dp = with(density) { pixels(text, style).toDp() }
        val values =
            summaries.all.map { summary ->
                (summary.tiles(StatsFilter()) + summary.missTiles()).map { it.value?.text(formats) ?: NO_VALUE }
            }
        val valueWidths = values.flatten().distinct().associateWith { width(it, valueStyle) }
        val sample = SAMPLES.maxOf { width(it.text(formats), valueStyle) }
        val cells =
            tiles.indices.associate { index ->
                val value = maxOf(a = values.maxOf { valueWidths.getValue(it[index]) }, b = sample)
                val pieces = labels[index].unbreakablePieces(locale)
                val longest = pieces.maxOfOrNull { pixels(it, labelStyle) } ?: 0
                val word = with(density) { longest.toDp() }
                tiles[index].tag to
                    CellWidths(
                        side = value + STAT_GAP + word + STAT_ROUNDING,
                        stacked = maxOf(a = value, b = word) + STAT_ROUNDING,
                        lines =
                            LabelLines(oneLine = pixels(labels[index], labelStyle), word = longest) { width ->
                                val label = labels[index]
                                measurer
                                    .measure(label, labelStyle, constraints = Constraints(maxWidth = width))
                                    .lineCount
                            },
                    )
            }
        val shown = EVERY_STATS_FILTER.zip(summaries.all) { filter, summary -> summary.tiles(filter) }
        val lists = shown + listOf(summaries.all.first().missTiles())
        StatWidths(cells = cells, lists = lists.map { list -> list.map { cells.getValue(it.tag) } }.distinct())
    }
}

/** The least widths of every statistic by its tag, and of every list of statistics in order. */
internal data class StatWidths(val cells: Map<String, CellWidths>, val lists: List<List<CellWidths>>)

/**
 * The least widths of a statistic: its value beside the longest word of its label, the wider of the two stacked, and
 * the label's own for one line, two lines and so on.
 */
internal data class CellWidths(val side: Dp, val stacked: Dp, val lines: LabelLines)

/**
 * A label's least widths in pixels for one line, two lines and so on: one line as wide as the label, and no width less
 * than its longest [word]. Each further width is searched with [lineCount], the lines the label takes at a width, only
 * when a row first asks for it, and then kept, so a row that fits on one line measures no wrapping at all.
 */
internal class LabelLines(oneLine: Int, val word: Int, private val lineCount: (width: Int) -> Int) {
    private val widths = mutableListOf(maxOf(a = oneLine, b = word))

    /** The least width at which the label takes no more than [lines] lines. */
    fun width(lines: Int): Int {
        while (widths.size < lines) {
            widths += search(lines = widths.size + 1)
        }
        return widths[lines - 1]
    }

    // The least width from the longest word up to the last width kept at which the label takes no more than lines.
    private fun search(lines: Int): Int {
        var low = word
        var high = widths.last()
        while (low < high) {
            val middle = (low + high) / 2
            if (lineCount(middle) <= lines) high = middle else low = middle + 1
        }
        return low
    }
}

private val SAMPLES = listOf(StatValue.Count(9_999), StatValue.Share(1.0), StatValue.Decimal(99.9))
private val STAT_GAP = 8.dp
private val STAT_ROUNDING = 1.dp

// One statistic: its value with its label beside it, or under it where the row has no room for that.
@Composable
private fun StatLine(tile: StatTile, isStacked: Boolean) {
    val formats = rememberStatFormats()
    val modifier = Modifier.semantics(mergeDescendants = true) {}.testTag("stat_${tile.tag}")
    val value: @Composable (Modifier) -> Unit = { placed ->
        Text(
            text = tile.value?.text(formats) ?: NO_VALUE,
            modifier = placed.testTag("stat_value"),
            style = MaterialTheme.typography.titleMedium,
        )
    }
    val label: @Composable (Modifier) -> Unit = { placed ->
        Text(
            text = stringResource(tile.label),
            modifier = placed,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
    if (isStacked) {
        Column(modifier) {
            value(Modifier)
            label(Modifier)
        }
    } else {
        Row(modifier, horizontalArrangement = Arrangement.spacedBy(STAT_GAP)) {
            value(Modifier.alignByBaseline())
            label(Modifier.weight(1f).alignByBaseline())
        }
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
