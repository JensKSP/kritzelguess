/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess

/** Test-only skeleton graph: every undirected 8-neighbor edge belongs to exactly one emitted path. */
internal object ReferencePolylines {
    private const val CHAIN_DEGREE = 2
    private const val HALF_PIXEL = .5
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
        // First stop every chain at its actual endpoint or junction; never simplify through a branch.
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
            val x = index % width + dx
            val y = index / width + dy
            if (x in 0 until width && y in 0 until height && mask[y * width + x]) y * width + x else null
        }

    private fun edge(first: Int, second: Int): Long =
        minOf(a = first, b = second).toLong() shl Int.SIZE_BITS or maxOf(a = first, b = second).toLong()

    /** Ramer-Douglas-Peucker drops only raster jitter within half a source pixel; retained vertices never move. */
    fun simplify(path: List<Int>, width: Int, tolerance: Double = HALF_PIXEL): List<Int> {
        require(width > 0 && tolerance >= 0 && tolerance.isFinite())
        if (path.size <= CHAIN_DEGREE) {
            return path
        }
        val keep = BooleanArray(path.size)
        keep[0] = true
        keep[path.lastIndex] = true
        val pending = ArrayDeque<Pair<Int, Int>>()
        pending.add(0 to path.lastIndex)
        while (pending.isNotEmpty()) {
            val (first, last) = pending.removeLast()
            val farthest =
                (first + 1 until last).maxByOrNull { index ->
                    distanceSquared(point = path[index], first = path[first], last = path[last], width = width)
                }
            val maximumError = farthest?.let { index ->
                distanceSquared(point = path[index], first = path[first], last = path[last], width = width)
            }
            if (farthest != null && maximumError != null && maximumError > tolerance * tolerance) {
                keep[farthest] = true
                pending.add(first to farthest)
                pending.add(farthest to last)
            }
        }
        return path.filterIndexed { index, _ -> keep[index] }
    }

    private fun distanceSquared(point: Int, first: Int, last: Int, width: Int): Double {
        val x = (point % width).toDouble()
        val y = (point / width).toDouble()
        val ax = (first % width).toDouble()
        val ay = (first / width).toDouble()
        val dx = (last % width).toDouble() - ax
        val dy = (last / width).toDouble() - ay
        val length = dx * dx + dy * dy
        val t =
            if (length == 0.0) {
                0.0
            } else {
                (((x - ax) * dx + (y - ay) * dy) / length).coerceIn(minimumValue = 0.0, maximumValue = 1.0)
            }
        val errorX = x - (ax + t * dx)
        val errorY = y - (ay + t * dy)
        return errorX * errorX + errorY * errorY
    }
}
