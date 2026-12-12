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
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import de.koehlerspeyer.games.kritzelguess.R
import de.koehlerspeyer.games.kritzelguess.game.RecognitionTimes

/**
 * The fastest, average and slowest recognition per difficulty. A table where its words fit; on a narrow page or with
 * large text, one block per difficulty with a line per time.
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
    val headerWords = widestWord(headers, MaterialTheme.typography.labelMedium)
    val cellWords = widestWord(rows.flatMap { it.seconds }, MaterialTheme.typography.bodyMedium)
    val nameWords = widestWord(rows.map { it.name }, MaterialTheme.typography.bodyMedium)
    Column(Modifier.fillMaxWidth().testTag("stats_times"), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            text = stringResource(R.string.stats_times),
            modifier = Modifier.padding(top = 4.dp),
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.primary,
        )
        BoxWithConstraints {
            val column = maxWidth / (FIRST_COLUMN_WEIGHT + headers.size)
            val isTable = maxOf(a = headerWords, b = cellWords) < column && nameWords < column * FIRST_COLUMN_WEIGHT
            if (isTable) TimesTable(headers, rows) else TimesBlocks(headers, rows)
        }
    }
}

private data class TimesRow(val name: String, val seconds: List<String>)

@Composable
private fun TimesTable(headers: List<String>, rows: List<TimesRow>) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        TableLine(listOf("") + headers, isHeader = true)
        rows.forEach { row ->
            // TalkBack reads a row only with the header of each time, so a row alone still says which time is which.
            val description = listOf(row.name) + headers.zip(row.seconds) { header, time -> "$header $time" }
            TableLine(listOf(row.name) + row.seconds, description = description.joinToString(separator = ", "))
        }
    }
}

@Composable
private fun TableLine(cells: List<String>, isHeader: Boolean = false, description: String? = null) {
    val style = if (isHeader) MaterialTheme.typography.labelMedium else MaterialTheme.typography.bodyMedium
    val color = if (isHeader) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface
    // The description replaces the cells, so TalkBack does not read the bare times after it.
    val semantics =
        if (description == null) {
            Modifier.semantics(mergeDescendants = true) {}
        } else {
            Modifier.clearAndSetSemantics { contentDescription = description }
        }
    Row(Modifier.fillMaxWidth().then(semantics)) {
        Text(text = cells.first(), modifier = Modifier.weight(FIRST_COLUMN_WEIGHT), style = style, color = color)
        cells.drop(1).forEach { cell ->
            Text(
                text = cell,
                modifier = Modifier.weight(1f),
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

private const val FIRST_COLUMN_WEIGHT = 1.3f
private const val MS_PER_SECOND = 1000.0
