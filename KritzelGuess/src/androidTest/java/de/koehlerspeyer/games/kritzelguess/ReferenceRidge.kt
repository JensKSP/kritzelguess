/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess

import kotlin.math.floor
import kotlin.math.hypot

/** Test-only subpixel ridge positions recovered from the source's antialiased cross sections. */
internal object ReferenceRidge {
    private const val PIXEL_CENTER = .5
    private const val TANGENT_RADIUS = 3
    private const val CROSS_SECTION_RADIUS = 4.0
    private const val SAMPLE_STEP = .25
    private const val MAX_SHIFT = 1.0
    private const val CHANNEL_MAX = 255

    data class Point(val x: Double, val y: Double)

    fun refine(path: List<Int>, pixels: IntArray, width: Int, height: Int): List<Point> {
        require(width > 0 && height > 0 && width.toLong() * height == pixels.size.toLong())
        val isClosed = path.size > 1 && path.first() == path.last()
        return path.indices.map { index ->
            val center = Point(x = path[index] % width + PIXEL_CENTER, y = path[index] / width + PIXEL_CENTER)
            if (!isClosed && (index == 0 || index == path.lastIndex)) {
                center
            } else {
                val before =
                    path[neighbor(index = index, delta = -TANGENT_RADIUS, size = path.size, isClosed = isClosed)]
                val after = path[neighbor(index = index, delta = TANGENT_RADIUS, size = path.size, isClosed = isClosed)]
                val dx = (after % width - before % width).toDouble()
                val dy = (after / width - before / width).toDouble()
                val length = hypot(x = dx, y = dy)
                if (length == 0.0) {
                    center
                } else {
                    centerAcross(
                        center = center,
                        normal = Point(x = -dy / length, y = dx / length),
                        pixels = pixels,
                        width = width,
                        height = height,
                    )
                }
            }
        }
    }

    private fun neighbor(index: Int, delta: Int, size: Int, isClosed: Boolean): Int =
        if (isClosed) {
            Math.floorMod(index + delta, size - 1)
        } else {
            (index + delta).coerceIn(minimumValue = 0, maximumValue = size - 1)
        }

    private fun centerAcross(center: Point, normal: Point, pixels: IntArray, width: Int, height: Int): Point {
        var total = 0.0
        var moment = 0.0
        var offset = -CROSS_SECTION_RADIUS
        while (offset <= CROSS_SECTION_RADIUS) {
            val amount =
                ink(
                    x = center.x + normal.x * offset,
                    y = center.y + normal.y * offset,
                    pixels = pixels,
                    width = width,
                    height = height,
                )
            total += amount
            moment += offset * amount
            offset += SAMPLE_STEP
        }
        val shift =
            if (total == 0.0) 0.0 else (moment / total).coerceIn(minimumValue = -MAX_SHIFT, maximumValue = MAX_SHIFT)
        return Point(x = center.x + normal.x * shift, y = center.y + normal.y * shift)
    }

    private fun ink(x: Double, y: Double, pixels: IntArray, width: Int, height: Int): Double {
        val px = x - PIXEL_CENTER
        val py = y - PIXEL_CENTER
        val left = floor(px).toInt()
        val top = floor(py).toInt()
        val fx = px - left
        val fy = py - top
        fun value(column: Int, row: Int): Double =
            if (column in 0 until width && row in 0 until height) {
                1.0 - (pixels[row * width + column] and CHANNEL_MAX).toDouble() / CHANNEL_MAX
            } else {
                0.0
            }
        val upper = value(column = left, row = top) * (1 - fx) + value(column = left + 1, row = top) * fx
        val lower = value(column = left, row = top + 1) * (1 - fx) + value(column = left + 1, row = top + 1) * fx
        return upper * (1 - fy) + lower * fy
    }
}
