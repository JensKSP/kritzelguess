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
import org.junit.Assert.assertTrue
import org.junit.Test

class StatGridTest {
    // Each cell's needs: its widths for one line, two lines and so on, down to its least width.
    @Test
    fun evenWhereEveryCellFits() {
        assertEquals(listOf(156, 156), share(room = 312, needs = listOf(listOf(100, 80), listOf(120, 80))))
        assertEquals(listOf(157, 156), share(room = 313, needs = listOf(listOf(40, 30), listOf(40, 30))))
    }

    // A long number beside a short one: each takes one line where the row allows, and they share the rest.
    @Test
    fun oneLineWhereTheyAllFit() {
        assertEquals(listOf(205, 107), share(room = 312, needs = listOf(listOf(198, 120), listOf(100, 90))))
    }

    // The label that takes the most lines takes as few as the row allows; then a line is saved where it costs least.
    // Growing both evenly until one fit on one line left the other three lines here.
    @Test
    fun fewestLinesForTheTallestLabel() {
        assertEquals(listOf(115, 185), share(room = 300, needs = listOf(listOf(150, 100), listOf(250, 170, 100))))
        val three = listOf(listOf(100, 50), listOf(300, 150, 50), listOf(200, 50))
        assertEquals(listOf(120, 170, 70), share(room = 360, needs = three))
    }

    // A cell whose longest word needs more than an even share keeps it.
    @Test
    fun noWordBreaks() {
        assertEquals(listOf(186, 124), share(room = 310, needs = listOf(listOf(300, 161), listOf(150, 100))))
    }

    @Test
    fun evenWhereNoCellFits() {
        assertEquals(listOf(156, 156), share(room = 312, needs = listOf(listOf(200, 170), listOf(250, 160))))
    }

    @Test
    fun aCellAloneTakesTheRow() {
        assertEquals(listOf(300), share(room = 300, needs = listOf(listOf(500, 400))))
        assertEquals(listOf(300), share(room = 300, needs = listOf(listOf(20, 10))))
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

    // Cells that fit an even share on one line need no wrapping measured; others only up to the lines the row takes.
    @Test
    fun asksNoMoreLinesThanTheRowTakes() {
        val asked = mutableListOf<Int>()
        val needs = listOf(listOf(150, 120, 100, 90), listOf(250, 170, 140, 100))
        val split = { room: Int ->
            asked.clear()
            shareRow(
                room = room,
                least = needs.map { it.last() },
                needs =
                    needs.map { list ->
                        { lines: Int -> list[minOf(a = lines, b = list.size) - 1].also { asked += lines } }
                    },
            )
        }
        assertEquals(listOf(260, 260), split(520))
        assertEquals(listOf(1), asked.distinct())
        assertEquals(listOf(125, 175), split(300))
        assertEquals(listOf(1, 2), asked.distinct().sorted())
    }

    // A label of three 30 px words and spaces of 10: wrapped widths are searched only as they are asked for.
    @Test
    fun labelLinesAreMeasuredWhenAsked() {
        var measured = 0
        val label =
            LabelLines(oneLine = 110, word = 30) { width ->
                measured++
                when {
                    width >= 110 -> 1
                    width >= 70 -> 2
                    else -> 3
                }
            }
        assertEquals(110, label.width(1))
        assertEquals(0, measured)
        assertEquals(70, label.width(2))
        val searches = measured
        assertEquals(listOf(70, 30, 30), listOf(label.width(2), label.width(3), label.width(4)))
        assertTrue(measured > searches)
        val all = measured
        assertEquals(30, label.width(6))
        assertEquals(all, measured)
    }

    // Each cell's needs as a list: its widths for one line, two lines and so on, the last its least width.
    private fun share(room: Int, needs: List<List<Int>>) =
        shareRow(
            room = room,
            least = needs.map { it.last() },
            needs = needs.map { list -> { lines: Int -> list[minOf(a = lines, b = list.size) - 1] } },
        )

    private fun cell(side: Dp, stacked: Dp = side) =
        CellWidths(side = side, stacked = stacked, lines = LabelLines(oneLine = 0, word = 0) { 1 })
}
