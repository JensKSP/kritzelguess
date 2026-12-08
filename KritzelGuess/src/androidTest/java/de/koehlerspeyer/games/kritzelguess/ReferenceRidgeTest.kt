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

class ReferenceRidgeTest {
    @Test
    fun antialiasRecoversSubpixelRidge() {
        val width = 24
        val height = 20
        val expectedX = 12.2
        // Exact pixel coverage of a vertical source stroke, centered between pixel centers.
        val pixels =
            IntArray(width * height) { index ->
                val left = index % width.toDouble()
                val coverage =
                    (minOf(a = left + 1, b = expectedX + 2.24) - maxOf(a = left, b = expectedX - 2.24)).coerceIn(
                        minimumValue = 0.0,
                        maximumValue = 1.0,
                    )
                val level = ((1 - coverage) * 255).toInt()
                level or (level shl 8) or (level shl 16)
            }
        val path = (2 until 18).map { row -> row * width + 12 }
        val points = ReferenceRidge.refine(path = path, pixels = pixels, width = width, height = height)
        assertEquals(12.5, points.first().x, 0.0)
        assertEquals(12.5, points.last().x, 0.0)
        val amounts = (0 until width).map { column -> 1.0 - (pixels[column] and 255) / 255.0 }
        val rasterCenter = amounts.mapIndexed { column, amount -> (column + .5) * amount }.sum() / amounts.sum()
        assertTrue(abs(rasterCenter - expectedX) < .03)
        points.drop(1).dropLast(1).forEach { point -> assertEquals(rasterCenter, point.x, .001) }
        assertEquals(path.map { it / width + .5 }, points.map { it.y })
    }

    @Test
    fun emptySourceCannotInventOffset() {
        val path = listOf(11, 22, 33, 44)
        val points = ReferenceRidge.refine(path = path, pixels = IntArray(100) { -1 }, width = 10, height = 10)
        assertEquals(path.map { ReferenceRidge.Point(x = it % 10 + .5, y = it / 10 + .5) }, points)
    }
}
