/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import de.koehlerspeyer.games.kritzelguess.game.PlayerStats
import org.junit.Assert.assertEquals
import org.junit.Test

class StatGridTest {
    @Test
    fun evenWhereEveryCellFits() {
        assertEquals(listOf(156, 156), shareRow(room = 312, least = listOf(80, 80), needs = listOf(100, 120)))
        assertEquals(listOf(157, 156), shareRow(room = 313, least = listOf(30, 30), needs = listOf(40, 40)))
    }

    // A long number beside a short one: the short one gets what it needs, the long one the rest.
    @Test
    fun spareRoomGoesToTheNeighbour() {
        assertEquals(listOf(167, 145), shareRow(room = 312, least = listOf(120, 90), needs = listOf(198, 145)))
        assertEquals(listOf(106, 206), shareRow(room = 312, least = listOf(50, 50), needs = listOf(100, 200)))
        assertEquals(
            listOf(100, 130, 130),
            shareRow(room = 360, least = listOf(50, 50, 50), needs = listOf(100, 300, 200)),
        )
    }

    // A cell whose longest word needs more than an even share keeps it, even beside a neighbour that would like more.
    @Test
    fun noWordBreaks() {
        assertEquals(listOf(161, 149), shareRow(room = 310, least = listOf(161, 100), needs = listOf(300, 150)))
    }

    @Test
    fun evenWhereNoCellFits() {
        assertEquals(listOf(156, 156), shareRow(room = 312, least = listOf(100, 100), needs = listOf(200, 250)))
    }

    @Test
    fun aCellAloneTakesTheRow() {
        assertEquals(listOf(300), shareRow(room = 300, least = listOf(400), needs = listOf(500)))
        assertEquals(listOf(300), shareRow(room = 300, least = listOf(10), needs = listOf(20)))
    }

    // Two columns hold a wide cell where its row partner is narrow, in every list. Where two wide cells share a row,
    // the
    // columns stay as long as the row fits with the labels under their numbers; one list that does not fit even so
    // makes every grid use one column.
    @Test
    fun columnsFitEveryRow() {
        val narrow = listOf(cell(100.dp), cell(100.dp))
        val wide = listOf(cell(161.dp), cell(100.dp), cell(150.dp))
        assertEquals(2, fittingColumns(most = 2, width = 320.dp, lists = listOf(narrow, wide)))
        val pair = listOf(cell(side = 170.dp, stacked = 100.dp), cell(side = 160.dp, stacked = 90.dp))
        assertEquals(2, fittingColumns(most = 2, width = 320.dp, lists = listOf(narrow, pair)))
        val tooWide = listOf(cell(side = 200.dp, stacked = 170.dp), cell(side = 200.dp, stacked = 150.dp))
        assertEquals(1, fittingColumns(most = 2, width = 320.dp, lists = listOf(narrow, tooWide)))
        assertEquals(4, fittingColumns(most = 4, width = 560.dp, lists = listOf(narrow + narrow)))
    }

    // The widths are measured once for the same inputs, such as on returning to the statistics tab, and again for
    // others, such as another text size.
    @Test
    fun widthsAreKeptPerInputs() {
        val summaries = FilterSummaries(PlayerStats())
        var measured = 0
        val measure = {
            measured++
            StatWidths(cells = emptyMap(), lists = emptyList())
        }
        summaries.widths(inputs = 1f, measure = measure)
        summaries.widths(inputs = 1f, measure = measure)
        assertEquals(1, measured)
        summaries.widths(inputs = 2f, measure = measure)
        assertEquals(2, measured)
    }

    private fun cell(side: Dp, stacked: Dp = side) = CellWidths(side = side, stacked = stacked)
}
