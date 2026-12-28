/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.drawing

import kotlin.math.ceil
import kotlin.math.hypot
import kotlin.math.sqrt

/** How far the eraser reaches around the finger, in units of the paper, where a line is 24 units wide. */
internal const val ERASER_RADIUS = 40f

/** A spot on the paper. */
internal data class PaperSpot(val x: Float, val y: Float)

/** One rub with the eraser, from putting it down to lifting it. [before] is what undo brings back. */
internal data class Rub(val before: List<Stroke>, val spot: PaperSpot)

/**
 * What is left of the strokes when the eraser moves from [from] to [to]. A stroke that it crosses falls into the parts
 * on both sides. Strokes that it does not touch stay the same objects.
 */
internal fun List<Stroke>.rubbed(from: PaperSpot, to: PaperSpot): List<Stroke> {
    val way = hypot(x = to.x - from.x, y = to.y - from.y)
    val steps = ceil(way / (ERASER_RADIUS / 2)).toInt().coerceAtLeast(1)
    return (1..steps).fold(this) { strokes, step ->
        val share = step.toFloat() / steps
        val spot = PaperSpot(x = from.x + (to.x - from.x) * share, y = from.y + (to.y - from.y) * share)
        strokes.flatMap { it.without(spot) }
    }
}

private fun Stroke.without(spot: PaperSpot): List<Stroke> {
    if (points.isBeside(spot)) return listOf(this)
    val shown = points.asDrawn()
    val gaps = shown.zipWithNext { start, end -> gap(start, end, spot) }
    return when {
        points.size == 1 && points.single().isUnder(spot) -> emptyList()
        gaps.all { it == null } -> listOf(this)
        else -> shown.split(gaps, spot).filter { it.isWorthKeeping() }.map { copy(points = it) }
    }
}

private fun List<StrokePoint>.split(
    gaps: List<ClosedFloatingPointRange<Float>?>,
    spot: PaperSpot,
): List<List<StrokePoint>> {
    val parts = mutableListOf(take(1).filterNot { it.isUnder(spot) }.toMutableList())
    gaps.forEachIndexed { index, gap ->
        val start = this[index]
        val end = this[index + 1]
        if (gap == null) {
            parts.last() += end
        } else {
            if (gap.start > 0) parts.last() += between(start, end, gap.start)
            parts += mutableListOf<StrokePoint>()
            if (gap.endInclusive < 1) parts.last() += listOf(between(start, end, gap.endInclusive), end)
        }
    }
    return parts
}

// Most strokes lie far away. The curve never leaves the area of its points, so this needs no closer look.
private fun List<StrokePoint>.isBeside(spot: PaperSpot): Boolean =
    all { it.x >= spot.x + ERASER_RADIUS } ||
        all { it.x <= spot.x - ERASER_RADIUS } ||
        all { it.y >= spot.y + ERASER_RADIUS } ||
        all { it.y <= spot.y - ERASER_RADIUS }

private fun StrokePoint.isUnder(spot: PaperSpot) = hypot(x = x - spot.x, y = y - spot.y) < ERASER_RADIUS

// The part of the way from start to end that lies under the eraser, or null if it passes beside it.
private fun gap(start: StrokePoint, end: StrokePoint, spot: PaperSpot): ClosedFloatingPointRange<Float>? {
    val dx = end.x - start.x
    val dy = end.y - start.y
    val fx = start.x - spot.x
    val fy = start.y - spot.y
    val a = dx * dx + dy * dy
    val b = fx * dx + fy * dy
    val root = b * b - a * (fx * fx + fy * fy - ERASER_RADIUS * ERASER_RADIUS)
    if (a == 0f || root <= 0) return null
    val first = ((-b - sqrt(root)) / a).coerceAtLeast(0f)
    val last = ((-b + sqrt(root)) / a).coerceAtMost(1f)
    return if (first < last) first..last else null
}

// A crumb of a line would look like a dot that nobody has drawn.
private fun List<StrokePoint>.isWorthKeeping(): Boolean =
    zipWithNext { start, end -> hypot(x = end.x - start.x, y = end.y - start.y) }.sum() >= SHORTEST_PART

private const val SHORTEST_PART = 8f
