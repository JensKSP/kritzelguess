/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess

import androidx.compose.ui.geometry.Offset
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class CaptureDrawingTest {
    @Test
    fun keepsAuthoredPaceAndPauses() {
        val drawing = CaptureDrawing.parse(source("[[1,2,0],[6,2,300],[11,2,400]],[[0,0,600],[1,1,700]]"), "cat", 24f)
        val points = drawing.strokes.first().points
        val path = StrokeTimeline(points.map { Offset(x = it.x, y = it.y) }, 2f, points.map { it.timestampMs })
        assertEquals(400L, path.durationMs)
        assertEquals(6f, path.pointAt(.75f).x, .001f)
        assertEquals(600L, drawing.strokes[1].points[0].timestampMs)
        assertEquals(24f, drawing.strokes.last().width, 0f)
    }

    @Test
    fun detectsMissingCorners() {
        val planned = CaptureDrawing.parse(source("[[0,0,0],[50,40,100],[100,0,200]]"), "cat", 24f)
        val short = CaptureDrawing.parse(source("[[0,0,0],[100,0,200]]"), "cat", 24f)
        assertEquals(.4f, maxTraceDeviation(planned, short), .001f)
        assertEquals(0f, maxTraceDeviation(planned, planned), .001f)
    }

    @Test
    fun rejectsInvalidTakes() {
        listOf(
                "",
                "[]",
                "[[0,0,0]]",
                "[[0,0,1],[0,1,0]]",
                "[[0,0,0],[1025,1,100]]",
                "[[0,0,0],[0,1,100]],[[1,1,101],[2,2,200]]",
            )
            .forEach {
                assertThrows(IllegalArgumentException::class.java) { CaptureDrawing.parse(source(it), "cat", 24f) }
            }
        assertThrows(IllegalArgumentException::class.java) {
            CaptureDrawing.parse(source("[[0,0,0],[0,1,100]]"), "fish", 24f)
        }
    }

    private fun source(strokes: String) = JSONObject("""{"version":1,"target":"cat","strokes":[$strokes]}""")
}
