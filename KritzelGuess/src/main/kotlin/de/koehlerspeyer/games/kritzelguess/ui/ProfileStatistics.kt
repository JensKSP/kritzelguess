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
                StatList(summary = summary, filter = filter, columns = columns, least = widths.least)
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

// The numbers: what was played and recognized, then what was not recognized.
@Composable
private fun StatList(summary: StatsSummary, filter: StatsFilter, columns: Int, least: Map<String, Dp>) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        StatGrid(items = summary.tiles(filter), columns = columns, least = { least.getValue(it.tag) }) { StatLine(it) }
        HorizontalDivider(Modifier.padding(top = 4.dp), color = MaterialTheme.colorScheme.outlineVariant)
        Text(
            text = stringResource(R.string.stats_not_recognized),
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.primary,
        )
        StatGrid(items = summary.missTiles(), columns = columns, least = { least.getValue(it.tag) }) { StatLine(it) }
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

// The width each statistic needs at least, by its tag, and for every filter the statistics it shows in order, and the
// misses: the grids take as many columns as every such list fits side by side, so switching filters never changes the
// columns.
// Each statistic counts with its widest value under any filter, also those the filter hides, at its real size and at
// least that of a few digits, beside the longest word of its label, so no word breaks. A row then shares what is left
// by need, so a label narrows before the grid drops a column. Worked out once per history, language and text size.
@Composable
private fun rememberStatWidths(summaries: FilterSummaries): StatWidths {
    val formats = rememberStatFormats()
    val every = remember(summaries) { summaries.all.map { it.tiles(StatsFilter()) + it.missTiles() } }
    val values = remember(every, formats) { every.map { tiles -> tiles.map { it.value?.text(formats) ?: NO_VALUE } } }
    val unique = remember(values) { values.flatten().distinct() }
    val words = wordWidths(every.first().map { stringResource(it.label) }, MaterialTheme.typography.bodySmall)
    val widths = lineWidths(unique, MaterialTheme.typography.titleMedium)
    val sample = widestLine(SAMPLES.map { it.text(formats) }, MaterialTheme.typography.titleMedium)
    return remember(values, widths, words, sample) {
        val byText = unique.zip(widths).toMap()
        val least =
            every
                .first()
                .mapIndexed { index, tile ->
                    val value = maxOf(a = values.maxOf { byText.getValue(it[index]) }, b = sample)
                    tile.tag to value + STAT_GAP + words[index] + STAT_ROUNDING
                }
                .toMap()
        val shown = EVERY_STATS_FILTER.zip(summaries.all) { filter, summary -> summary.tiles(filter) }
        val lists =
            (shown + listOf(summaries.all.first().missTiles())).map { tiles -> tiles.map { least.getValue(it.tag) } }
        StatWidths(least = least, lists = lists.distinct())
    }
}

private data class StatWidths(val least: Map<String, Dp>, val lists: List<List<Dp>>)

private val SAMPLES = listOf(StatValue.Count(9_999), StatValue.Share(1.0), StatValue.Decimal(99.9))
private val STAT_GAP = 8.dp
private val STAT_ROUNDING = 1.dp

@Composable
private fun StatLine(tile: StatTile) {
    val formats = rememberStatFormats()
    val value = tile.value?.text(formats) ?: NO_VALUE
    Row(
        Modifier.semantics(mergeDescendants = true) {}.testTag("stat_${tile.tag}"),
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
