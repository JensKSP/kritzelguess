/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui

import org.junit.Assert.assertEquals
import org.junit.Test

class StatGridTest {
    @Test
    fun evenWhereEveryCellFits() {
        assertEquals(listOf(156, 156), shareRow(room = 312, needs = listOf(100, 120)))
        assertEquals(listOf(157, 156), shareRow(room = 313, needs = listOf(40, 40)))
    }

    // A long number beside a short one: the short one gets what it needs, the long one the rest.
    @Test
    fun spareRoomGoesToTheNeighbour() {
        assertEquals(listOf(167, 145), shareRow(room = 312, needs = listOf(198, 145)))
        assertEquals(listOf(106, 206), shareRow(room = 312, needs = listOf(100, 200)))
        assertEquals(listOf(100, 130, 130), shareRow(room = 360, needs = listOf(100, 300, 200)))
    }

    @Test
    fun evenWhereNoCellFits() {
        assertEquals(listOf(156, 156), shareRow(room = 312, needs = listOf(200, 250)))
    }

    @Test
    fun aCellAloneTakesTheRow() {
        assertEquals(listOf(300), shareRow(room = 300, needs = listOf(500)))
        assertEquals(listOf(300), shareRow(room = 300, needs = listOf(20)))
    }
}
