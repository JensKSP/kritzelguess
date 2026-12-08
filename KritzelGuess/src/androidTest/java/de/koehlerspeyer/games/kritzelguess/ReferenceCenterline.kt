/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess

/** Test tracing only: Zhang–Suen thinning, CACM 27(3), 1984, https://doi.org/10.1145/357994.358023. */
internal object ReferenceCenterline {
    private const val NEIGHBORS = 8
    private const val MIN_NEIGHBORS = 2
    private const val MAX_NEIGHBORS = 6
    private const val NORTH = 1
    private const val EAST = 4
    private const val SOUTH = 16
    private const val WEST = 64
    private const val BORDER = 2

    fun thin(source: BooleanArray, width: Int, height: Int): BooleanArray {
        require(width > 0 && height > 0 && width.toLong() * height == source.size.toLong())
        val stride = width + BORDER
        val padded = BooleanArray(stride * (height + BORDER))
        for (row in 0 until height) {
            source.copyInto(
                destination = padded,
                destinationOffset = (row + 1) * stride + 1,
                startIndex = row * width,
                endIndex = (row + 1) * width,
            )
        }
        // P2..P9 clockwise: N, NE, E, SE, S, SW, W, NW.
        val offsets = intArrayOf(-stride, -stride + 1, 1, stride + 1, stride, stride - 1, -1, -stride - 1)
        var removed: Int
        do {
            val first = eraseBoundary(pixels = padded, stride = stride, offsets = offsets, isSecondPass = false)
            val second = eraseBoundary(pixels = padded, stride = stride, offsets = offsets, isSecondPass = true)
            removed = first + second
        } while (removed > 0)
        return BooleanArray(source.size) { index -> padded[(index / width + 1) * stride + index % width + 1] }
    }

    private fun eraseBoundary(pixels: BooleanArray, stride: Int, offsets: IntArray, isSecondPass: Boolean): Int {
        val erased = mutableListOf<Int>()
        val rows = pixels.size / stride
        for (row in 1 until rows - 1) {
            for (column in 1 until stride - 1) {
                val index = row * stride + column
                if (pixels[index] && isRemovable(neighborhood(pixels, index, offsets), isSecondPass)) erased += index
            }
        }
        // Each subiteration reads one immutable neighborhood image; never delete while examining its neighbors.
        erased.forEach { pixels[it] = false }
        return erased.size
    }

    private fun neighborhood(pixels: BooleanArray, index: Int, offsets: IntArray): Int {
        var code = 0
        offsets.forEachIndexed { bit, offset -> if (pixels[index + offset]) code = code or (1 shl bit) }
        return code
    }

    private fun isRemovable(code: Int, isSecondPass: Boolean): Boolean {
        val neighbors = Integer.bitCount(code)
        val firstMask = if (isSecondPass) NORTH or EAST or WEST else NORTH or EAST or SOUTH
        val secondMask = if (isSecondPass) NORTH or SOUTH or WEST else EAST or SOUTH or WEST
        return neighbors in MIN_NEIGHBORS..MAX_NEIGHBORS &&
            transitions(code) == 1 &&
            code and firstMask != firstMask &&
            code and secondMask != secondMask
    }

    private fun transitions(code: Int): Int =
        (0 until NEIGHBORS).count { bit ->
            val current = 1 shl bit
            val next = 1 shl (bit + 1) % NEIGHBORS
            code and current == 0 && code and next != 0
        }
}
