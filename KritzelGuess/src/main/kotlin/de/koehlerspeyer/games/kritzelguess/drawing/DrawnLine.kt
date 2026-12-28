/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.drawing

import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.hypot
import kotlin.math.sqrt

/** How far, in units of the paper, straight lines may leave the curve that [traceStroke] draws. */
internal const val LINE_ACCURACY = 2f

/**
 * Points whose straight connections follow the line as the player sees it. [traceStroke] rounds every corner, so after
 * a fast move the ink lies far beside the points of the finger. Close points stay as they are.
 */
internal fun List<StrokePoint>.asDrawn(): List<StrokePoint> {
    val corners = 1..<lastIndex
    if (corners.all { cornerCut(it) <= LINE_ACCURACY }) return this
    val line = mutableListOf(first())
    corners.forEach { index ->
        val start = between(start = this[index - 1], end = this[index], share = .5f)
        val end = between(start = this[index], end = this[index + 1], share = .5f)
        val steps = ceil(sqrt(cornerCut(index) / LINE_ACCURACY)).toInt().coerceAtLeast(1)
        line += start
        (1..<steps).mapTo(line) { step ->
            val share = step.toFloat() / steps
            between(
                start = between(start = start, end = this[index], share = share),
                end = between(start = this[index], end = end, share = share),
                share = share,
            )
        }
        line += end
    }
    line += last()
    return line.filterIndexed { index, point -> point != line.getOrNull(index + 1) }
}

// A curve through the midpoints beside a corner passes it at a quarter of the corner's height, or at an eighth of the
// change between both ways where the line turns back.
private const val CUT_OF_THE_HEIGHT = 4
private const val CUT_AT_A_TURN = 8

// How far the drawn curve stays away from the point at a corner. Points in a row leave it on their line.
private fun List<StrokePoint>.cornerCut(index: Int): Float {
    val before = this[index - 1]
    val corner = this[index]
    val after = this[index + 1]
    val inX = corner.x - before.x
    val inY = corner.y - before.y
    val outX = after.x - corner.x
    val outY = after.y - corner.y
    val isTurningBack = inX * outX + inY * outY <= 0
    val chord = hypot(x = after.x - before.x, y = after.y - before.y)
    return if (isTurningBack || chord == 0f) {
        hypot(x = outX - inX, y = outY - inY) / CUT_AT_A_TURN
    } else {
        abs(inX * outY - inY * outX) / chord / CUT_OF_THE_HEIGHT
    }
}

internal fun between(start: StrokePoint, end: StrokePoint, share: Float) =
    StrokePoint(
        x = start.x + (end.x - start.x) * share,
        y = start.y + (end.y - start.y) * share,
        timestampMs = start.timestampMs + ((end.timestampMs - start.timestampMs) * share).toLong(),
    )
