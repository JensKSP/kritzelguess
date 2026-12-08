/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ReferenceCenterlineTest {
    @Test
    fun thinEndpointsAndBranchesStay() {
        val mask =
            mask(
                ".......",
                "...#...",
                "...#...",
                ".#####.",
                "...#...",
                "...#...",
                ".......",
            )
        assertArrayEquals(mask, ReferenceCenterline.thin(mask, width = 7, height = 7))
    }

    @Test
    fun thickRingRetainsItsHole() {
        val mask =
            mask(
                ".........",
                ".#######.",
                ".#######.",
                ".##...##.",
                ".##...##.",
                ".##...##.",
                ".#######.",
                ".#######.",
                ".........",
            )
        val result = ReferenceCenterline.thin(mask, width = 9, height = 9)
        assertTrue(result.count { it } < mask.count { it })
        assertEquals(1, countInkOrBackgroundRegions(result, width = 9, isForeground = true))
        assertEquals(2, countInkOrBackgroundRegions(result, width = 9, isForeground = false))
        assertFalse(result[4 * 9 + 4])
    }

    @Test
    fun edgePathRemainsConnected() {
        val mask = mask("##...", ".##..", "..##.", "...##", "....#")
        val original = mask.copyOf()
        val result = ReferenceCenterline.thin(mask, width = 5, height = 5)
        assertArrayEquals(original, mask)
        assertTrue(result.any { it })
        assertEquals(1, countInkOrBackgroundRegions(result, width = 5, isForeground = true))
        assertTrue(result.indices.all { !result[it] || original[it] })
        assertArrayEquals(result, ReferenceCenterline.thin(result, width = 5, height = 5))
    }

    private fun mask(vararg rows: String): BooleanArray {
        require(rows.isNotEmpty() && rows.all { it.length == rows.first().length })
        return rows.joinToString("").map { it == '#' }.toBooleanArray()
    }

    private fun countInkOrBackgroundRegions(mask: BooleanArray, width: Int, isForeground: Boolean): Int {
        val visited = BooleanArray(mask.size)
        var count = 0
        for (start in mask.indices) {
            if (mask[start] == isForeground && !visited[start]) {
                count++
                flood(start = start, mask = mask, width = width, isForeground = isForeground, visited = visited)
            }
        }
        return count
    }

    private fun flood(start: Int, mask: BooleanArray, width: Int, isForeground: Boolean, visited: BooleanArray) {
        val pending = ArrayDeque<Int>()
        pending.add(start)
        visited[start] = true
        while (pending.isNotEmpty()) {
            val current = pending.removeFirst()
            for (next in
                neighbors(index = current, width = width, height = mask.size / width, isForeground = isForeground)) {
                if (!visited[next] && mask[next] == isForeground) {
                    visited[next] = true
                    pending.add(next)
                }
            }
        }
    }

    private fun neighbors(index: Int, width: Int, height: Int, isForeground: Boolean): List<Int> {
        val result = mutableListOf<Int>()
        for (dy in -1..1) {
            for (dx in -1..1) {
                val isNeighbor = (dx != 0 || dy != 0) && (isForeground || dx == 0 || dy == 0)
                val x = index % width + dx
                val y = index / width + dy
                if (isNeighbor && x in 0 until width && y in 0 until height) result += y * width + x
            }
        }
        return result
    }
}
