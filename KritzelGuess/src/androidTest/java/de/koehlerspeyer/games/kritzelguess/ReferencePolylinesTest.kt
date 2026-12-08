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
    fun closedCycleStaysClosed() {
        val mask = mask(listOf("..#..", ".#.#.", "#...#", ".#.#.", "..#.."))
        val paths = ReferencePolylines.trace(mask, width = 5, height = 5)
        assertEdgeCoverage(mask = mask, width = 5, paths = paths)
        val ring = paths.single()
        assertEquals(ring.first(), ring.last())
        val simplified = ReferencePolylines.simplify(ring, width = 5)
        assertEquals(simplified.first(), simplified.last())
        assertTrue(simplified.size >= 4)
    }

    @Test
    fun disconnectedDotsAreRetained() {
        val mask = mask(listOf("###....", ".......", "....#..", ".......", "...###."))
        val paths = ReferencePolylines.trace(mask, width = 7, height = 5)
        assertEdgeCoverage(mask = mask, width = 7, paths = paths)
        assertTrue(paths.any { it == listOf(18) })
        assertEquals(mask.indices.filter { mask[it] }.toSet(), paths.flatten().toSet())
    }

    @Test
    fun halfPixelJitterKeepsEndpoints() {
        val path = listOf(10, 11, 22, 23, 34)
        val simplified = ReferencePolylines.simplify(path, width = 10)
        assertEquals(listOf(path.first(), path.last()), simplified)
        // Each original vertex is within 1/sqrt(5) pixels of that line, strictly below half a pixel.
        val maxErrorSquared = path.maxOf { point ->
            val x = (point % 10).toDouble()
            val y = (point / 10).toDouble()
            val cross = 2 * x - 4 * (y - 1)
            cross * cross / 20
        }
        assertTrue(maxErrorSquared <= .25)
    }

    private fun mask(rows: List<String>): BooleanArray = rows.joinToString("").map { it == '#' }.toBooleanArray()

    private fun assertEdgeCoverage(mask: BooleanArray, width: Int, paths: List<List<Int>>) {
        val expected = mutableSetOf<Set<Int>>()
        val height = mask.size / width
        for (first in mask.indices.filter { mask[it] }) {
            for (second in mask.indices.filter { mask[it] && it > first }) {
                val dx = abs(first % width - second % width)
                val dy = abs(first / width - second / width)
                if (dx <= 1 && dy <= 1) expected += setOf(first, second)
            }
        }
        val actual = paths.flatMap { it.zipWithNext().map { pair -> setOf(pair.first, pair.second) } }
        assertEquals(expected, actual.toSet())
        assertEquals("Every undirected edge must be emitted once", expected.size, actual.size)
        assertTrue(paths.flatten().all { it in 0 until width * height && mask[it] })
    }
}
