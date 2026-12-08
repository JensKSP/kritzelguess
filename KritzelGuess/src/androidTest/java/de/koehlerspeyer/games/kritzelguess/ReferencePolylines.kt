/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess

/** Test-only skeleton graph: every nonredundant 8-neighbor edge belongs to exactly one emitted path. */
internal object ReferencePolylines {
    private const val CHAIN_DEGREE = 2
    private val offsets = listOf(-1 to -1, 0 to -1, 1 to -1, -1 to 0, 1 to 0, -1 to 1, 0 to 1, 1 to 1)

    fun trace(mask: BooleanArray, width: Int, height: Int): List<List<Int>> {
        require(width > 0 && height > 0 && width.toLong() * height == mask.size.toLong())
        val graph =
            Array(mask.size) { index ->
                if (mask[index]) {
                    neighbors(mask = mask, width = width, height = height, index = index)
                } else {
                    emptyList()
                }
            }
        val visited = mutableSetOf<Long>()
        val paths = mutableListOf<List<Int>>()
        // First stop every chain at its actual endpoint or junction; never combine across a branch.
        for (start in mask.indices.filter { mask[it] && graph[it].size != CHAIN_DEGREE }) {
            if (graph[start].isEmpty()) {
                paths += listOf(start)
            }
            appendPaths(start = start, graph = graph, visited = visited, paths = paths)
        }
        // The remaining edges are closed degree-two cycles, including disconnected rings.
        for (start in mask.indices) {
            appendPaths(start = start, graph = graph, visited = visited, paths = paths)
        }
        return paths
    }

    private fun appendPaths(
        start: Int,
        graph: Array<List<Int>>,
        visited: MutableSet<Long>,
        paths: MutableList<List<Int>>,
    ) {
        for (next in graph[start]) {
            if (edge(first = start, second = next) !in visited) {
                paths += walk(start = start, next = next, graph = graph, visited = visited)
            }
        }
    }

    private fun walk(start: Int, next: Int, graph: Array<List<Int>>, visited: MutableSet<Long>): List<Int> {
        val path = mutableListOf(start)
        var previous = start
        var current = next
        while (true) {
            visited += edge(first = previous, second = current)
            path += current
            val following =
                if (current != start && graph[current].size == CHAIN_DEGREE) {
                    graph[current].first { it != previous }
                } else {
                    null
                }
            if (following == null || edge(first = current, second = following) in visited) {
                break
            }
            previous = current
            current = following
        }
        return path
    }

    private fun neighbors(mask: BooleanArray, width: Int, height: Int, index: Int): List<Int> =
        offsets.mapNotNull { (dx, dy) ->
            val x = index % width
            val y = index / width
            val nx = x + dx
            val ny = y + dy
            val isInBounds = nx in 0 until width && ny in 0 until height
            // A diagonal shortcut around an existing orthogonal corner makes a triangle, not extra source ink.
            val isShortcut = isInBounds && dx != 0 && dy != 0 && (mask[y * width + nx] || mask[ny * width + x])
            if (isInBounds && mask[ny * width + nx] && !isShortcut) ny * width + nx else null
        }

    private fun edge(first: Int, second: Int): Long =
        minOf(a = first, b = second).toLong() shl Int.SIZE_BITS or maxOf(a = first, b = second).toLong()
}
