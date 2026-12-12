/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess

import androidx.compose.ui.geometry.Offset
import de.koehlerspeyer.games.kritzelguess.drawing.DrawingDocument
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class CaptureDrawingTest {
    private val scene =
        """{"players":[{"name":"Hans","symbol":"HAT"},{"name":"Maria","symbol":"EDELWEISS"},""" +
            """{"name":"Alex","symbol":"PRETZEL"},{"name":"Mia","symbol":"HEART"}],""" +
            """"artist":"Maria","playerCount":2,"roundSeconds":60,"drawAtMs":1950}"""

    @Test
    fun keepsRosterAndArtistSymbol() {
        val take = CaptureScene(JSONObject(scene))
        assertEquals(listOf("Hans", "Maria", "Alex", "Mia"), take.names)
        assertEquals(listOf("Maria", "Hans"), take.activeNames)
        assertEquals("EDELWEISS", take.symbol.name)
        assertEquals(take.activeNames, CaptureScene(take.report()).activeNames)
    }

    @Test
    fun rejectsInvalidScenes() {
        listOf(
                scene.replace(oldValue = "Hans", newValue = "mia"),
                scene.replace(oldValue = "HAT", newValue = "HEART"),
                scene.replace(oldValue = "HAT", newValue = "INVALID"),
                scene.replace(oldValue = "Hans", newValue = " "),
                scene.replace(oldValue = "60", newValue = "61"),
                scene.replace(oldValue = "1950", newValue = "61000"),
                scene.replace(oldValue = "Count\":2", newValue = "Count\":5"),
                scene.replace(oldValue = "artist\":\"Maria", newValue = "artist\":\"Lee"),
            )
            .forEach { assertThrows(IllegalArgumentException::class.java) { CaptureScene(JSONObject(it)) } }
    }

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
        val planned = CaptureDrawing.parse(source("[[0,0,0],[50,40,10],[100,0,20]]"), "cat", 24f)
        val short = CaptureDrawing.parse(source("[[0,0,0],[100,0,20]]"), "cat", 24f)
        val deviation = maxTraceDeviation(planned, short)
        assertEquals(.4f, deviation, .001f)
        assertEquals(0f, maxTraceDeviation(planned, planned), .001f)
        LocalReferenceTrace.verifyTimedDeviation(.03f)
        assertThrows(IllegalStateException::class.java) { LocalReferenceTrace.verifyTimedDeviation(deviation) }
        assertThrows(IllegalStateException::class.java) { LocalReferenceTrace.verifyTimedDeviation(.0301f) }
    }

    @Test
    fun freezesActiveStrokeEvidence() {
        val document = DrawingDocument()
        document.begin(x = 10f, y = 20f, time = 0L)
        val progress = TraceProgress(strokeIndex = 0, frameCount = 1, elapsedMs = 100)
        val evidence = progress.evidence(document)
        document.finish()
        document.clear()
        assertEquals(true, evidence.getBoolean("hasActiveStroke"))
        assertEquals(1, evidence.getInt("visibleStrokes"))
    }

    @Test
    fun detectsSkippedEdges() {
        val edges = "[[0,0,0],[100,0,220],[100,100,440],[0,100,660]"
        val planned = CaptureDrawing.parse(source("$edges,[0,0,670],[100,100,680]]"), "cat", 24f)
        val short = CaptureDrawing.parse(source("$edges,[100,100,680]]"), "cat", 24f)
        assertEquals(.5f, maxTraceDeviation(planned, short), .005f)
        assertEquals(.5f, maxTraceDeviation(planned = short, actual = planned), .005f)
    }

    @Test
    fun coversLateDrawingStarts() {
        val take = CaptureScene(JSONObject(scene).put("roundSeconds", 120).put("drawAtMs", 110_000))
        assertEquals(118_000L, take.startTimeoutMs(2000L))
        assertEquals(10_000L, CaptureScene(JSONObject(scene)).startTimeoutMs(2000L))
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
