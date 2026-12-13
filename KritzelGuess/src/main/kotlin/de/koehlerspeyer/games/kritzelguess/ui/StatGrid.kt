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
 * Rows of [columns] statistics within [width]. The cells of a row share its width as [shareRow] splits it: by need, so
 * a long number takes the room its neighbour can spare, and so that the label taking the most lines takes as few as the
 * row allows. Where a row's statistics do not fit side by side beside their labels, such as two five-digit numbers on a
 * phone, [cell] puts each label under its number, which keeps the columns. Each cell gets at least the width [widths]
 * gives its item, the widths [fittingColumns] also decides the columns by: a text's own minimum width counts the space
 * after its longest word, so a row that fits by its words could look too narrow and split evenly, breaking a word. Each
 * row is as tall as its tallest cell as measured, so wrapped text is never cut off, and rows lie closer than columns,
 * so long histories fit a phone without scrolling.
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
            SharedRow(cells = cells, isStacked = isStacked) { row.forEach { cell(it, isStacked) } }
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

// Cells side by side, as wide as shareRow makes them from the width each needs for its label to take one line, two
// lines and so on, down to its least width. Beside its value a label gets what the cell leaves it, one pixel spared
// for rounding. Least widths are rounded down, so rows that fittingColumns lets fit still fit; they spare a dp for
// that.
@Composable
private fun SharedRow(cells: List<CellWidths>, isStacked: Boolean, content: @Composable () -> Unit) {
    Layout(content = content, modifier = Modifier.fillMaxWidth()) { measurables, constraints ->
        val gap = GRID_SPACING.toPx().toInt()
        val least = cells.map { (if (isStacked) it.stacked else it.side).toPx().toInt() }
        val needs = measurables.mapIndexed { index, measurable ->
            val label = cells[index].lines
            val beside = if (isStacked) 0 else measurable.maxIntrinsicWidth(Constraints.Infinity) - label.width(1)
            val need = { lines: Int ->
                val width = label.width(lines)
                if (width <= label.word) least[index] else maxOf(a = least[index], b = beside + width + 1)
            }
            need
        }
        val room = (constraints.maxWidth - gap * (cells.size - 1)).coerceAtLeast(0)
        val widths = shareRow(room = room, least = least, needs = needs)
        val placed =
            measurables.zip(widths) { cell, width -> cell.measure(Constraints(minWidth = width, maxWidth = width)) }
        layout(width = constraints.maxWidth, height = placed.maxOfOrNull { it.height } ?: 0) {
            placed.fold(0) { x, cell ->
                cell.placeRelative(x = x, y = 0)
                x + cell.width + gap
            }
        }
    }
}

/**
 * Splits [room] pixels between cells that need, each, the width its function in [needs] gives for its label to take no
 * more than so many lines, never less than its [least] width, at which no word breaks, and reaching it as the lines
 * grow. When every cell fits an even share on one line, the cells are even, so columns line up from row to row.
 * Otherwise the cells take as few lines as the row allows for the label that takes the most, then the room left saves
 * lines where that costs least, and what is left after that goes to every cell evenly. Only when the least widths do
 * not fit together are the cells even after all. No cell is asked for more lines than the row then takes.
 */
internal fun shareRow(room: Int, least: List<Int>, needs: List<(lines: Int) -> Int>): List<Int> {
    val even = room / needs.size
    if (needs.all { it(1) <= even } || least.sum() > room) {
        return spread(left = room, widths = List(needs.size) { 0 })
    }
    var most = 1
    while (needs.sumOf { it(most) } > room) {
        most++
    }
    val lines = MutableList(needs.size) { most }
    fun width(index: Int, count: Int = lines[index]) = needs[index](count)
    fun saving(index: Int) = width(index, lines[index] - 1) - width(index)
    while (true) {
        val left = room - needs.indices.sumOf { width(it) }
        val cheapest = needs.indices.filter { lines[it] > 1 }.minByOrNull { saving(it) }
        if (cheapest == null || saving(cheapest) > left) break
        lines[cheapest]--
    }
    val widths = needs.indices.map { width(it) }
    return spread(left = room - widths.sum(), widths = widths)
}

// The widths, with left pixels added as evenly as whole pixels allow.
private fun spread(left: Int, widths: List<Int>): List<Int> = widths.mapIndexed { index, width ->
    width + left / widths.size + if (index < left % widths.size) 1 else 0
}

private val GRID_SPACING = 10.dp
private val ROW_SPACING = 6.dp
