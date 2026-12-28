/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess

import androidx.compose.ui.geometry.Rect
import de.koehlerspeyer.games.kritzelguess.drawing.DrawingBounds
import de.koehlerspeyer.games.kritzelguess.drawing.DrawingSnapshot
import de.koehlerspeyer.games.kritzelguess.drawing.Stroke
import de.koehlerspeyer.games.kritzelguess.drawing.StrokePoint
import de.koehlerspeyer.games.kritzelguess.drawing.ViewportTransform
import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DrawingTraceAreaTest {
    @Test
    fun portraitAndLandscapeMargins() {
        val source =
            snapshot(listOf(point(x = 0f, y = 0f), point(x = 1024f, y = 0f), point(x = 1024f, y = 512f)), width = 32f)
        val areas =
            listOf(
                area(
                    canvas = Rect(left = 30f, top = 80f, right = 1110f, bottom = 2000f),
                    content = Rect(left = 30f, top = 600f, right = 1110f, bottom = 1600f),
                    controls =
                        listOf(
                            Rect(left = 60f, top = 100f, right = 1080f, bottom = 400f),
                            Rect(left = 60f, top = 1650f, right = 1080f, bottom = 1970f),
                        ),
                ),
                area(
                    canvas = Rect(left = 0f, top = 40f, right = 1900f, bottom = 1120f),
                    content = Rect(left = 0f, top = 300f, right = 1400f, bottom = 1120f),
                    controls = listOf(Rect(left = 1450f, top = 60f, right = 1880f, bottom = 1100f)),
                ),
            )
        areas.forEach { area ->
            val fitted = area.fit(source)
            val ink = area.inkBounds(fitted)
            assertTrue(ink.left >= area.content.left + area.margin - .01f)
            assertTrue(ink.top >= area.content.top + area.margin - .01f)
            assertTrue(ink.right <= area.content.right - area.margin + .01f)
            assertTrue(ink.bottom <= area.content.bottom - area.margin + .01f)
            assertTrue(area.controls.none { it.overlaps(ink) })
            assertEquals(area.safe.center.x, ink.center.x, .001f)
            assertEquals(area.safe.center.y, ink.center.y, .001f)
            assertTrue(
                abs(ink.width - area.safe.width) < .01f || abs(ink.height - area.safe.height) < .01f,
            )
            val points = fitted.strokes.single().points
            assertEquals(2f, (points[1].x - points[0].x) / (points[2].y - points[1].y), .001f)
            assertEquals(source.strokes.single().width, fitted.strokes.single().width)
            assertEquals(source.strokes.single().points.map { it.timestampMs }, points.map { it.timestampMs })
            assertFalse(source == fitted)
        }
    }

    @Test
    fun panelMayStandOnEitherSide() {
        val canvas = Rect(left = 0f, top = 0f, right = 1900f, bottom = 1000f)
        assertEquals(canvas, canvas.beside(null))
        val onTheRight = Rect(left = 1450f, top = 20f, right = 1880f, bottom = 980f)
        val onTheLeft = Rect(left = 20f, top = 20f, right = 450f, bottom = 980f)
        assertEquals(canvas.copy(right = 1450f), canvas.beside(onTheRight))
        assertEquals(canvas.copy(left = 450f), canvas.beside(onTheLeft))
        // Some canvases already end at the panel.
        listOf(canvas.copy(right = 1440f) to onTheRight, canvas.copy(left = 460f) to onTheLeft).forEach { (it, panel) ->
            assertEquals(it, it.beside(panel))
        }
    }

    @Test
    fun dotKeepsBrushRadius() {
        val area =
            area(
                canvas = Rect(left = 0f, top = 0f, right = 1000f, bottom = 1000f),
                content = Rect(left = 0f, top = 100f, right = 1000f, bottom = 900f),
                controls = emptyList(),
            )
        val drawing = area.fit(snapshot(listOf(point(x = 200f, y = 400f)), width = 80f))
        val ink = area.inkBounds(drawing)
        assertEquals(area.safe.center.x, ink.center.x, .001f)
        assertEquals(area.safe.center.y, ink.center.y, .001f)
        assertTrue(ink.width > 0)
    }

    @Test
    fun reportsMissingInk() {
        val canvas = Rect(left = 0f, top = 0f, right = 1000f, bottom = 1000f)
        val area = area(canvas = canvas, content = canvas, controls = emptyList())
        val planned = area.fit(snapshot(listOf(point(x = 0f, y = 0f), point(x = 100f, y = 100f)), width = 24f))
        val actual = planned.copy(strokes = emptyList())
        assertEquals(0, area.report(actual).getJSONArray("ink").length())
        assertEquals(4, area.report(planned).getJSONArray("ink").length())
        assertEquals(1f, maxTraceDeviation(planned, actual), 0f)
    }

    @Test(expected = IllegalArgumentException::class)
    fun oversizedBrushFails() {
        val area =
            area(
                canvas = Rect(left = 0f, top = 0f, right = 1000f, bottom = 1000f),
                content = Rect(left = 100f, top = 100f, right = 200f, bottom = 200f),
                controls = emptyList(),
            )
        area.fit(snapshot(listOf(point(x = 0f, y = 0f), point(x = 100f, y = 100f)), width = 200f))
    }

    private fun area(canvas: Rect, content: Rect, controls: List<Rect>) =
        DrawingTraceArea(
            canvas = canvas,
            content = content,
            controls = controls,
            margin = 48f,
            viewport =
                ViewportTransform(screenWidth = canvas.width, screenHeight = canvas.height, bounds = DrawingBounds()),
        )

    private fun point(x: Float, y: Float) = StrokePoint(x, y, timestampMs = 123)

    private fun snapshot(points: List<StrokePoint>, width: Float) =
        DrawingSnapshot(
            listOf(Stroke(points, width)),
            revision = 0,
            editEpoch = 0,
        )
}
