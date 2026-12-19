/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.drawing

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PlacedInkTest {
    @Test
    fun everyDrawingStaysInItsPlace() {
        DRAWINGS.forEach { (name, strokes) ->
            listOf(PLACE, WIDE_PLACE, TINY_PLACE).forEach { place ->
                InkAnchor.entries.forEach { anchor ->
                    val ink = checkNotNull(placeInk(strokes, place, FIT.copy(anchor = anchor))).inkBounds(strokes)
                    assertTrue(
                        "$name leaves $place: $ink",
                        ink.left >= place.left - TOLERANCE &&
                            ink.top >= place.top - TOLERANCE &&
                            ink.right <= place.right + TOLERANCE &&
                            ink.bottom <= place.bottom + TOLERANCE,
                    )
                    assertEquals(name, place.left + place.right, ink.left + ink.right, TOLERANCE)
                }
            }
        }
    }

    @Test
    fun animalsStandAndKitesFloat() {
        DRAWINGS.forEach { (name, strokes) ->
            val standing = checkNotNull(placeInk(strokes, PLACE, FIT)).inkBounds(strokes)
            assertEquals(name, PLACE.bottom, standing.bottom, TOLERANCE)
            val floating =
                checkNotNull(placeInk(strokes, PLACE, FIT.copy(anchor = InkAnchor.Center))).inkBounds(strokes)
            assertEquals(name, PLACE.top + PLACE.bottom, floating.top + floating.bottom, TOLERANCE)
        }
    }

    @Test
    fun proportionsAndDirectionStay() {
        val strokes = listOf(stroke(100f to 200f, 900f to 600f))
        val placed = checkNotNull(placeInk(strokes, PLACE, FIT))
        val width = placed.mapX(900f) - placed.mapX(100f)
        val height = placed.mapY(600f) - placed.mapY(200f)
        assertTrue(width > 0 && height > 0)
        assertEquals(2f, width / height, TOLERANCE)
    }

    @Test
    fun wholePaperKeepsVisibleLines() {
        val strokes = DRAWINGS.getValue("whole paper")
        val placed = checkNotNull(placeInk(strokes, PLACE, FIT))
        assertEquals(PLACE.width, placed.inkBounds(strokes).width, TOLERANCE)
        assertEquals(FIT.minLineWidth, placed.lineWidth(BRUSH), 0f)
    }

    @Test
    fun tinyScribbleIsNoBlob() {
        listOf("dot", "scribble").forEach { name ->
            val strokes = DRAWINGS.getValue(name)
            val placed = checkNotNull(placeInk(strokes, PLACE, FIT))
            assertEquals(name, FIT.maxScale, placed.scale, 0f)
            assertEquals(name, BRUSH * FIT.maxScale, placed.lineWidth(BRUSH), TOLERANCE)
            assertTrue(name, placed.inkBounds(strokes).height < PLACE.height / 4)
        }
    }

    @Test
    fun positionOnPaperDoesNotMatter() {
        val strokes = DRAWINGS.getValue("house")
        val moved = strokes.map { line ->
            line.copy(points = line.points.map { it.copy(x = it.x - 700f, y = it.y + 400f) })
        }
        val expected = checkNotNull(placeInk(strokes, PLACE, FIT))
        val actual = checkNotNull(placeInk(moved, PLACE, FIT))
        assertEquals(expected.scale, actual.scale, 0f)
        assertEquals(expected.mapX(500f), actual.mapX(-200f), TOLERANCE)
        assertEquals(expected.mapY(500f), actual.mapY(900f), TOLERANCE)
    }

    @Test
    fun everyStrokeHasItsOwnWidth() {
        val strokes =
            listOf(stroke(0f to 0f, 1000f to 0f, width = 200f), stroke(0f to 1000f, 1000f to 1000f, width = 10f))
        val ink = checkNotNull(placeInk(strokes, PLACE, FIT)).inkBounds(strokes)
        assertEquals(PLACE.bottom, ink.bottom, TOLERANCE)
        assertTrue(ink.top >= PLACE.top)
    }

    @Test
    fun emptyDrawingHasNoPlace() {
        assertNull(placeInk(emptyList(), PLACE, FIT))
        assertNull(placeInk(listOf(Stroke(points = emptyList(), width = BRUSH)), PLACE, FIT))
        assertNotNull(placeInk(listOf(Stroke(emptyList(), BRUSH), stroke(1f to 1f)), PLACE, FIT))
    }

    private companion object {
        const val BRUSH = 24f
        const val TOLERANCE = .01f
        val PLACE = DrawingBounds(left = 50f, top = 80f, right = 150f, bottom = 200f)
        val WIDE_PLACE = DrawingBounds(left = 0f, top = 0f, right = 300f, bottom = 40f)
        // Smaller than the thinnest line.
        val TINY_PLACE = DrawingBounds(left = 10f, top = 10f, right = 12f, bottom = 13f)
        val FIT = InkFit(minLineWidth = 4f, maxScale = .25f)

        val DRAWINGS =
            mapOf(
                "dot" to listOf(stroke(512f to 512f)),
                "scribble" to listOf(stroke(500f to 500f, 540f to 520f, 510f to 550f)),
                "flat line" to listOf(stroke(60f to 400f, 980f to 400f)),
                "upright line" to listOf(stroke(700f to 20f, 700f to 1000f)),
                "very wide" to listOf(stroke(-400f to 500f, 600f to 560f, 1400f to 480f)),
                "very tall" to listOf(stroke(500f to -300f, 540f to 600f, 490f to 1300f)),
                "off center" to listOf(stroke(900f to 30f, 1010f to 20f, 950f to 140f)),
                "sparse" to listOf(stroke(20f to 20f), stroke(1000f to 900f), stroke(40f to 980f)),
                "whole paper" to listOf(stroke(12f to 12f, 1012f to 12f, 1012f to 1012f, 12f to 1012f, 12f to 12f)),
                "house" to
                    listOf(
                        stroke(300f to 800f, 300f to 500f, 500f to 300f, 700f to 500f, 700f to 800f, 300f to 800f),
                        stroke(460f to 800f, 460f to 650f, 540f to 650f, 540f to 800f),
                    ),
                "invisible brush" to listOf(stroke(100f to 100f, 900f to 300f, width = 0f)),
            )

        fun stroke(vararg points: Pair<Float, Float>, width: Float = BRUSH) =
            Stroke(points.map { (x, y) -> StrokePoint(x = x, y = y, timestampMs = 0) }, width)
    }
}
