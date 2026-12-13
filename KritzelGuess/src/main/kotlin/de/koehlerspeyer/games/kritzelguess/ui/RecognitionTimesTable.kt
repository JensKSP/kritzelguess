/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import de.koehlerspeyer.games.kritzelguess.R
import de.koehlerspeyer.games.kritzelguess.game.RecognitionTimes

/**
 * The fastest, average and slowest recognition per difficulty. A table with a column per difficulty where its words
 * fit; on a narrow page or with large text, one block per difficulty with a line per time.
 */
@Composable
internal fun RecognitionTimesTable(times: List<RecognitionTimes>) {
    if (times.isEmpty()) return
    val formats = rememberStatFormats()
    val headers =
        listOf(
            stringResource(R.string.stats_fastest),
            stringResource(R.string.stats_average),
            stringResource(R.string.stats_slowest),
        )
    val rows = times.map { time ->
        val seconds =
            listOf(time.fastestMs, time.averageMs, time.slowestMs).map { ms ->
                stringResource(R.string.stats_seconds, formats.decimal(ms / MS_PER_SECOND))
            }
        TimesRow(name = stringResource(time.difficulty.label), seconds = seconds)
    }
    // Each difficulty gets the room of its own name or longest time, so one long name does not widen every column.
    val names = lineWidths(rows.map { it.name }, MaterialTheme.typography.labelSmall)
    val cells = lineWidths(rows.flatMap { it.seconds }, MaterialTheme.typography.bodyMedium).chunked(headers.size)
    val columns = names.zip(cells) { name, row -> maxOf(a = name, b = row.max()) + COLUMN_GAP }
    val labelWords = widestWord(headers, MaterialTheme.typography.labelMedium)
    val labelLines = widestLine(headers, MaterialTheme.typography.labelMedium)
    Column(Modifier.fillMaxWidth().testTag("stats_times"), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            text = stringResource(R.string.stats_times),
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.primary,
        )
        // The labels get the rest, up to one line each, and must keep their longest word whole.
        BoxWithConstraints {
            val labelWidth =
                minOf(a = labelLines + ROUNDING, b = maxWidth - columns.fold(0.dp) { sum, column -> sum + column })
            if (labelWidth > labelWords) {
                TimesTable(headers = headers, rows = rows, widths = TableWidths(label = labelWidth, columns = columns))
            } else {
                TimesBlocks(headers, rows)
            }
        }
    }
}

private data class TimesRow(val name: String, val seconds: List<String>)

// A line per time with a column per difficulty, so three difficulties take no more height than one.
@Composable
private fun TimesTable(headers: List<String>, rows: List<TimesRow>, widths: TableWidths) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        TableLine(listOf("") + rows.map { it.name }, widths = widths, isHeader = true)
        headers.forEachIndexed { index, header ->
            val cells = rows.map { it.seconds[index] }
            // TalkBack reads a line only with the difficulty of each time, so a line alone still says which is which.
            val description = listOf(header) + rows.zip(cells) { row, time -> "${row.name} $time" }
            TableLine(
                listOf(header) + cells,
                widths = widths,
                description = description.joinToString(separator = ", "),
            )
        }
    }
}

// The label column's width, and each difficulty's least width; the difficulties share what is left in that ratio.
private data class TableWidths(val label: Dp, val columns: List<Dp>)

@Composable
private fun TableLine(
    cells: List<String>,
    widths: TableWidths,
    isHeader: Boolean = false,
    description: String? = null,
) {
    val label = MaterialTheme.typography.labelMedium
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val style = if (isHeader) MaterialTheme.typography.labelSmall else MaterialTheme.typography.bodyMedium
    val color = if (isHeader) muted else MaterialTheme.colorScheme.onSurface
    // The description replaces the cells, so TalkBack does not read the bare times after it.
    val semantics =
        if (description == null) {
            Modifier.semantics(mergeDescendants = true) {}
        } else {
            Modifier.clearAndSetSemantics { contentDescription = description }
        }
    Row(Modifier.fillMaxWidth().then(semantics), verticalAlignment = Alignment.CenterVertically) {
        Text(text = cells.first(), modifier = Modifier.width(widths.label), style = label, color = muted)
        cells.drop(1).zip(widths.columns).forEach { (cell, width) ->
            Text(
                text = cell,
                modifier = Modifier.weight(width.value),
                style = style,
                color = color,
                textAlign = TextAlign.End,
            )
        }
    }
}

// TalkBack reads each difficulty as one item: its name and the three times.
@Composable
private fun TimesBlocks(headers: List<String>, rows: List<TimesRow>) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        rows.forEach { row ->
            Column(Modifier.fillMaxWidth().semantics(mergeDescendants = true) {}) {
                Text(text = row.name, style = MaterialTheme.typography.bodyMedium)
                headers.zip(row.seconds).forEach { (header, seconds) ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = header,
                            modifier = Modifier.weight(1f),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(text = seconds, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        }
    }
}

private val COLUMN_GAP = 6.dp
private val ROUNDING = 1.dp
private const val MS_PER_SECOND = 1000.0
