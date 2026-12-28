/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui.campaign

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import de.koehlerspeyer.games.kritzelguess.ui.polygon
import kotlin.math.min

/**
 * The outline of an object to draw, in pixels of the bundled example. Most objects are one closed line. A few have
 * several [pieces], such as a pair of flip-flops.
 */
internal class PromptOutline(val pieces: List<List<Offset>>) {
    private val corners = pieces.flatten()
    private val origin = Offset(x = corners.minOf { it.x }, y = corners.minOf { it.y })
    val size = Size(width = corners.maxOf { it.x } - origin.x, height = corners.maxOf { it.y } - origin.y)

    /** The shape as large as [room] allows, standing on its lower edge like a drawing. */
    fun fit(room: Rect): Path {
        val scale = min(a = room.width / size.width, b = room.height / size.height)
        val start = Offset(x = room.center.x - size.width * scale / 2, y = room.bottom - size.height * scale)
        return Path().apply {
            pieces.forEach { piece -> addPath(polygon(piece.map { (it - origin) * scale + start })) }
        }
    }
}

/**
 * Traces the bundled example of [promptId], a picture of [side] by [side] pixels. Returns null when [isInk] finds
 * nothing to trace.
 */
internal fun traceExample(promptId: String, side: Int, isInk: (x: Int, y: Int) -> Boolean): PromptOutline? {
    // The outside needs a margin around the drawing to reach all its sides.
    val picture = IntRect(offset = IntOffset.Zero, size = IntSize(width = side, height = side))
    val ink =
        CampaignShapeMask(side + 2 * MARGIN).filledWhere { cell ->
            val pixel = cell - IntOffset(x = MARGIN, y = MARGIN)
            picture.contains(pixel) && isInk(pixel.x, pixel.y)
        }
    val shapes = traceShapes(if (promptId in THIN || promptId in LOOSE) ink.grown(THIN_LINE) else ink)
    // Anything beside the largest shape is usually a stain or another object.
    val pieces = if (promptId in LOOSE) shapes else shapes.take(1)
    return if (pieces.isEmpty()) null else PromptOutline(pieces.map { it.smoothBorder() })
}

// Without their legs, sticks and tails, nobody could tell what these are. So their lines count as part of the shape.
private val THIN =
    setOf(
        "acorn",
        "anchor",
        "ant",
        "birdhouse",
        "bow_and_arrow",
        "canoe",
        "carriage",
        "cat",
        "caterpillar",
        "church",
        "crab",
        "fish",
        "flag",
        "helicopter",
        "iron",
        "kite",
        "knight",
        "ladder",
        "leaf",
        "lollipop",
        "maypole",
        "popsicle",
        "rocking_horse",
        "snail",
        "snowman",
        "spider",
        "spider_web",
        "stork",
    )

// These are more than one piece: a second shoe, the rays, a clapper.
private val LOOSE = setOf("bell", "candle", "flip_flops", "sun")

// Thick enough for a line to outlast the end of the tracing, where loose ones are dropped.
private const val THIN_LINE = 3
private const val MARGIN = 16
