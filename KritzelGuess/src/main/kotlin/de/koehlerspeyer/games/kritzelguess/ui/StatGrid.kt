/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Rows of [columns] statistics within [width]. The cells of a row share its width by need, as [shareRow] splits it, so
 * a long number takes the room its neighbour can spare and its label wraps less. Where a row's statistics do not fit
 * side by side beside their labels, such as two five-digit numbers on a phone, [cell] puts each label under its number,
 * which keeps the columns. Each cell gets at least the width [widths] gives its item, the widths [fittingColumns] also
 * decides the columns by: a text's own minimum width counts the space after its longest word, so a row that fits by its
 * words could look too narrow and split evenly, breaking a word. Each row is as tall as its tallest cell as measured,
 * so wrapped text is never cut off, and rows lie closer than columns, so long histories fit a phone without scrolling.
 */
@Composable
internal fun <T> StatGrid(
    items: List<T>,
    columns: Int,
    width: Dp,
    widths: (T) -> CellWidths,
    cell: @Composable (item: T, isStacked: Boolean) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(ROW_SPACING)) {
        items.chunked(columns).forEach { row ->
            val cells = row.map(widths)
            val isStacked = !cells.fit(width) { it.side }
            SharedRow(least = cells.map { if (isStacked) it.stacked else it.side }) {
                row.forEach { cell(it, isStacked) }
            }
        }
    }
}

/**
 * The most columns, up to [most], for [lists] of statistics, such as one list for each filter: every row of every list,
 * filled in order, fits [width], with its labels under their numbers where that is what it takes.
 */
internal fun fittingColumns(most: Int, width: Dp, lists: List<List<CellWidths>>): Int =
    (most downTo 2).firstOrNull { count ->
        lists.all { cells -> cells.chunked(count).all { row -> row.fit(width) { it.stacked } } }
    } ?: 1

// Whether the cells fit side by side within width when each takes the least width given.
private fun List<CellWidths>.fit(width: Dp, least: (CellWidths) -> Dp): Boolean =
    fold(GRID_SPACING * (size - 1)) { sum, cell -> sum + least(cell) } <= width

// Cells side by side, as wide as shareRow makes them from the width each needs at least and to show everything on one
// line. Whole pixels are rounded down, so rows that fittingColumns lets fit still fit; the widths spare a dp for that.
@Composable
private fun SharedRow(least: List<Dp>, content: @Composable () -> Unit) {
    Layout(content = content, modifier = Modifier.fillMaxWidth()) { cells, constraints ->
        val gap = GRID_SPACING.toPx().toInt()
        val widths =
            shareRow(
                room = (constraints.maxWidth - gap * (cells.size - 1)).coerceAtLeast(0),
                least = least.map { it.toPx().toInt() },
                needs = cells.map { it.maxIntrinsicWidth(Constraints.Infinity) },
            )
        val placed = cells.zip(widths) { cell, width -> cell.measure(Constraints(minWidth = width, maxWidth = width)) }
        layout(width = constraints.maxWidth, height = placed.maxOfOrNull { it.height } ?: 0) {
            placed.fold(0) { x, cell ->
                cell.placeRelative(x = x, y = 0)
                x + cell.width + gap
            }
        }
    }
}

/**
 * Splits [room] pixels between cells that need [least] pixels each so that no word breaks, and [needs] pixels each to
 * fit on one line. When every cell fits an even share, the cells are even, so columns line up from row to row. When
 * they all fit but not evenly, each gets what it needs and an even part of the rest. Otherwise the cells grow evenly
 * from their least widths, and each stops growing once it fits on one line, so a cell that needs little leaves the rest
 * to the others. Only when the least widths do not fit together are the cells even after all.
 */
internal fun shareRow(room: Int, least: List<Int>, needs: List<Int>): List<Int> {
    val wants = needs.zip(least) { need, minimum -> maxOf(a = need, b = minimum) }
    val even = room / wants.size
    return when {
        wants.all { it <= even } || least.sum() > room -> spread(left = room, widths = List(wants.size) { 0 })
        wants.sum() <= room -> spread(left = room - wants.sum(), widths = wants)
        else -> growEvenly(room = room, least = least, wants = wants)
    }
}

// The widths at the highest level up to which the cells, from their least widths, grow evenly within room, each up to
// what it wants; the pixels left go one each to cells still growing.
private fun growEvenly(room: Int, least: List<Int>, wants: List<Int>): List<Int> {
    fun fill(level: Int) = least.indices.sumOf { level.coerceIn(minimumValue = least[it], maximumValue = wants[it]) }
    var level = 0
    var step = wants.max()
    while (step > 0) {
        if (fill(level + step) <= room) level += step else step /= 2
    }
    val widths =
        least.indices.map { level.coerceIn(minimumValue = least[it], maximumValue = wants[it]) }.toMutableList()
    val growing = least.indices.filter { least[it] <= level && level < wants[it] }
    growing.take(room - widths.sum()).forEach { widths[it] += 1 }
    return widths
}

// The widths, with left pixels added as evenly as whole pixels allow.
private fun spread(left: Int, widths: List<Int>): List<Int> = widths.mapIndexed { index, width ->
    width + left / widths.size + if (index < left % widths.size) 1 else 0
}

private val GRID_SPACING = 10.dp
private val ROW_SPACING = 6.dp
