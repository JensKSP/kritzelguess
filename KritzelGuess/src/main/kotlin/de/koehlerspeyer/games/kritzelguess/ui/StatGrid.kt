/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Rows of up to [columns] statistics, and fewer where a cell would be narrower than [minCellWidth]. The cells of a row
 * share its width by need, as [shareRow] splits it, so a long number takes the room its neighbour can spare and its
 * label wraps less. Each row is as tall as its tallest cell as measured, so wrapped text is never cut off.
 */
@Composable
internal fun <T> StatGrid(items: List<T>, columns: Int, minCellWidth: Dp, cell: @Composable (T) -> Unit) {
    BoxWithConstraints {
        val fitting =
            ((maxWidth + GRID_SPACING) / (minCellWidth + GRID_SPACING))
                .toInt()
                .coerceIn(minimumValue = 1, maximumValue = columns)
        Column(verticalArrangement = Arrangement.spacedBy(GRID_SPACING)) {
            items.chunked(fitting).forEach { row -> SharedRow { row.forEach { cell(it) } } }
        }
    }
}

// Cells side by side, as wide as shareRow makes them from the width each needs to show everything on one line.
@Composable
private fun SharedRow(content: @Composable () -> Unit) {
    Layout(content = content, modifier = Modifier.fillMaxWidth()) { cells, constraints ->
        val gap = GRID_SPACING.roundToPx()
        val room = (constraints.maxWidth - gap * (cells.size - 1)).coerceAtLeast(0)
        val widths = shareRow(room = room, needs = cells.map { it.maxIntrinsicWidth(Constraints.Infinity) })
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
 * Splits [room] pixels between cells that need [needs] pixels each to fit on one line. When every cell fits an even
 * share, the cells are even, so columns line up from row to row. Otherwise a cell that needs less than an even share of
 * what is left gets just what it needs, smallest first, and the others share the rest evenly; room to spare once every
 * cell fits goes evenly to all. The grid chooses its columns so that an even share holds every cell's longest word
 * beside its number, so no cell gets less than that.
 */
internal fun shareRow(room: Int, needs: List<Int>): List<Int> {
    val widths = IntArray(needs.size)
    var left = room
    val waiting = needs.indices.sortedBy { needs[it] }.toMutableList()
    if (needs.any { it > room / needs.size }) {
        while (waiting.isNotEmpty() && needs[waiting.first()] <= left / waiting.size) {
            val index = waiting.removeAt(0)
            widths[index] = needs[index]
            left -= needs[index]
        }
    }
    val sharing = waiting.ifEmpty { needs.indices.toList() }
    sharing.forEachIndexed { order, index ->
        widths[index] += left / sharing.size + if (order < left % sharing.size) 1 else 0
    }
    return widths.toList()
}

private val GRID_SPACING = 10.dp
