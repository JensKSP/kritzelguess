/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.drawing

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** A phone on its side, whose right part a panel covers. */
class VisiblePaperTest {
    private val free = DrawingBounds(right = FREE_WIDTH, bottom = HEIGHT)

    @Test
    fun drawingInTheOpenStays() {
        // From the left edge of the screen to just before the panel, which is wider than the paper's own square.
        val strokes = onScreen(left = 20f, right = 360f)
        assertEquals(DrawingBounds(), shown(strokes))
        assertEquals(DrawingBounds(), shown(emptyList()))
    }

    @Test
    fun coveredDrawingMovesOut() {
        val strokes = onScreen(left = 200f, right = 400f)
        val ink = ink(strokes)
        val (view, placed) = placed(strokes)
        assertEquals(BLANK.scale, view.scale, TOLERANCE)
        assertEquals(FREE_WIDTH, placed.right, TOLERANCE)
        assertEquals(ink.top, placed.top, TOLERANCE)
        assertEquals(ink.width, placed.width, TOLERANCE)
    }

    @Test
    fun wideDrawingShrinks() {
        val strokes = onScreen(left = 20f, right = 680f)
        val (view, placed) = placed(strokes)
        assertTrue(view.scale < BLANK.scale)
        assertEquals(0f, placed.left, TOLERANCE)
        assertEquals(FREE_WIDTH, placed.right, TOLERANCE)
        assertTrue(placed.top >= 0f && placed.bottom <= HEIGHT)
    }

    @Test
    fun coveredScreenCountsAsFree() {
        val strokes = onScreen(left = 200f, right = 400f)
        val nothing = DrawingBounds(right = 0f, bottom = HEIGHT)
        assertEquals(DrawingBounds(), shown(strokes, nothing))
    }

    private fun shown(strokes: List<Stroke>, room: DrawingBounds = free) =
        visiblePaper(strokes = strokes, width = WIDTH, height = HEIGHT, free = room)

    private fun placed(strokes: List<Stroke>): Pair<ViewportTransform, DrawingBounds> {
        val view = ViewportTransform(screenWidth = WIDTH, screenHeight = HEIGHT, bounds = shown(strokes))
        return view to ink(strokes, view)
    }

    private fun ink(strokes: List<Stroke>, view: ViewportTransform = BLANK) =
        PlacedInk(scale = view.scale, offsetX = view.offsetX, offsetY = view.offsetY, minLineWidth = 0f)
            .inkBounds(strokes)

    // A line as a finger draws it on blank paper.
    private fun onScreen(left: Float, right: Float): List<Stroke> {
        val points =
            listOf(left to 100f, right to 200f).map { (x, y) ->
                StrokePoint(x = BLANK.toLogicalX(x), y = BLANK.toLogicalY(y), timestampMs = 0)
            }
        return listOf(Stroke(points, width = 24f))
    }

    private companion object {
        const val WIDTH = 697f
        const val HEIGHT = 344f
        const val FREE_WIDTH = 371f
        const val TOLERANCE = .01f
        val BLANK = ViewportTransform(screenWidth = WIDTH, screenHeight = HEIGHT, bounds = DrawingBounds())
    }
}
