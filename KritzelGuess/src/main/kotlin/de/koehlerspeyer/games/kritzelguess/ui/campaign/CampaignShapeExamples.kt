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
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import de.koehlerspeyer.games.kritzelguess.ui.polygon
import kotlin.math.min

/**
 * The outline of an object to draw, in pixels of the bundled example. Most shapes are one closed line. Any others are
 * [openings] in it, such as a hatch.
 */
internal class PromptOutline(val edge: List<Offset>, val openings: List<List<Offset>> = emptyList()) {
    private val origin = Offset(x = edge.minOf { it.x }, y = edge.minOf { it.y })
    val size = Size(width = edge.maxOf { it.x } - origin.x, height = edge.maxOf { it.y } - origin.y)

    /** The shape as large as [room] allows, standing on its lower edge like a drawing. */
    fun fit(room: Rect): GapShape {
        val scale = min(a = room.width / size.width, b = room.height / size.height)
        val start = Offset(x = room.center.x - size.width * scale / 2, y = room.bottom - size.height * scale)
        fun path(corners: List<Offset>) = polygon(corners.map { (it - origin) * scale + start })
        return GapShape(edge = path(edge), openings = openings.map { path(it) })
    }
}

internal data class GapShape(val edge: Path, val openings: List<Path>) {
    /** The shape without its openings, to be filled. */
    val area =
        Path().apply {
            fillType = PathFillType.EvenOdd
            (openings + edge).forEach { addPath(it) }
        }
}

/**
 * Traces the bundled example of [promptId], a picture of [side] by [side] pixels. Returns null when [isInk] finds
 * nothing to trace.
 */
internal fun traceExample(promptId: String, side: Int, isInk: (x: Int, y: Int) -> Boolean): PromptOutline? {
    val correction = CORRECTIONS[promptId] ?: ExampleCorrection()
    // The outside needs a margin around the drawing to reach all its sides.
    val picture = IntRect(offset = IntOffset.Zero, size = IntSize(width = side, height = side))
    val ink =
        CampaignShapeMask(side + 2 * MARGIN).filledWhere { cell ->
            val pixel = cell - IntOffset(x = MARGIN, y = MARGIN)
            picture.contains(pixel) && !correction.otherObject.contains(pixel) && isInk(pixel.x, pixel.y)
        }
    val shape = ink.filledWhere { cell -> correction.posts.any { it.translate(MARGIN, MARGIN).contains(cell) } }
    val edge = traceShape(shape)
    return if (edge.isEmpty()) {
        null
    } else {
        val openings = correction.openings.map { ink.areaAt(startX = it.x + MARGIN, startY = it.y + MARGIN) }
        PromptOutline(edge, openings.map { it.smoothBorder() })
    }
}

/**
 * What an example needs before its outline alone shows the object. [otherObject] is not part of the prompt, [posts] are
 * too thin to survive as single lines, and the area around each of the [openings] stays open.
 */
private data class ExampleCorrection(
    val otherObject: IntRect = IntRect.Zero,
    val posts: List<IntRect> = emptyList(),
    val openings: List<IntOffset> = emptyList(),
)

// The coop's example has a hen in front of it. Without its hatches and front legs, the coop is only a slab.
private val CORRECTIONS =
    mapOf(
        "chicken_coop" to
            ExampleCorrection(
                otherObject = IntRect(left = 74, top = 143, right = 224, bottom = 224),
                posts =
                    listOf(
                        IntRect(left = 138, top = 100, right = 148, bottom = 147),
                        IntRect(left = 184, top = 90, right = 194, bottom = 138),
                    ),
                openings = listOf(IntOffset(x = 66, y = 80), IntOffset(x = 108, y = 88)),
            ),
    )

private const val MARGIN = 16
