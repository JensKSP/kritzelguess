/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess

import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ReferencePolylinesTest {
    @Test
    fun branchEdgesCoveredExactlyOnce() {
        val rows = listOf("..#..", "..#..", "#####", ".....", ".....")
        val mask = mask(rows)
        val paths = ReferencePolylines.trace(mask, width = 5, height = 5)
        assertEdgeCoverage(mask = mask, width = 5, paths = paths)
        val endpoints = setOf(2, 10, 14)
        endpoints.forEach { point -> assertTrue(paths.any { it.first() == point || it.last() == point }) }
    }

    @Test
    fun orthogonalCornerIsOnePath() {
        val mask = mask(listOf("#.", "##"))
        val paths = ReferencePolylines.trace(mask = mask, width = 2, height = 2)
        assertEquals(1, paths.size)
        assertEquals(setOf(0, 2, 3), paths.single().toSet())
        assertEquals(3, paths.single().size)
        assertEdgeCoverage(mask = mask, width = 2, paths = paths)
    }

    @Test
    fun closedCycleStaysClosed() {
        val mask = mask(listOf("..#..", ".#.#.", "#...#", ".#.#.", "..#.."))
        val paths = ReferencePolylines.trace(mask, width = 5, height = 5)
        assertEdgeCoverage(mask = mask, width = 5, paths = paths)
        val ring = paths.single()
        assertEquals(ring.first(), ring.last())
    }

    @Test
    fun disconnectedDotsAreRetained() {
        val mask = mask(listOf("###....", ".......", "....#..", ".......", "...###."))
        val paths = ReferencePolylines.trace(mask, width = 7, height = 5)
        assertEdgeCoverage(mask = mask, width = 7, paths = paths)
        assertTrue(paths.any { it == listOf(18) })
        assertEquals(mask.indices.filter { mask[it] }.toSet(), paths.flatten().toSet())
    }

    private fun mask(rows: List<String>): BooleanArray = rows.joinToString("").map { it == '#' }.toBooleanArray()

    private fun assertEdgeCoverage(mask: BooleanArray, width: Int, paths: List<List<Int>>) {
        val expected = mutableSetOf<Set<Int>>()
        val height = mask.size / width
        for (first in mask.indices.filter { mask[it] }) {
            for (second in mask.indices.filter { mask[it] && it > first }) {
                val dx = abs(first % width - second % width)
                val dy = abs(first / width - second / width)
                val isCorner =
                    dx == 1 &&
                        dy == 1 &&
                        (mask[first / width * width + second % width] || mask[second / width * width + first % width])
                if (dx <= 1 && dy <= 1 && !isCorner) expected += setOf(first, second)
            }
        }
        val actual = paths.flatMap { it.zipWithNext().map { pair -> setOf(pair.first, pair.second) } }
        assertEquals(expected, actual.toSet())
        assertEquals("Every undirected edge must be emitted once", expected.size, actual.size)
        assertTrue(paths.flatten().all { it in 0 until width * height && mask[it] })
    }
}
