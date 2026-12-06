/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.drawing

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DrawingDocumentTest {
    @Test
    fun finishPreservesSnapshot() {
        val doc = DrawingDocument()
        doc.begin(x = 10f, y = 20f, time = 0)
        val snapshot = doc.snapshot()
        val uiVersion = doc.version.value
        assertFalse(doc.isUndoAvailable)
        doc.finish()
        assertEquals(snapshot, doc.snapshot())
        assertTrue(doc.version.value > uiVersion)
        assertTrue(doc.isUndoAvailable)
        assertFalse(doc.hasActiveStroke)
        val finishedVersion = doc.version.value
        doc.finish()
        assertEquals(finishedVersion, doc.version.value)
    }

    @Test
    fun snapshotAndTapCancellation() {
        val doc = DrawingDocument()
        doc.begin(x = 10f, y = 20f, time = 1)
        val captured = doc.snapshot()
        doc.append(x = 30f, y = 40f, time = 2)
        doc.finish()
        assertEquals(1, captured.strokes.single().points.size)
        val finished = doc.snapshot()
        assertEquals(2, finished.strokes.single().points.size)
        doc.begin(x = 50f, y = 60f, time = 3)
        doc.finish()
        val withTap = doc.snapshot()
        assertEquals(1, withTap.strokes.last().points.size)
        assertFalse(doc.hasActiveStroke)
    }

    @Test
    fun clampUndoAndClear() {
        val doc = DrawingDocument()
        val viewport = ViewportTransform(screenWidth = 400f, screenHeight = 800f, bounds = DrawingBounds())
        doc.begin(x = viewport.toLogicalX(-10f), y = viewport.toLogicalY(2000f), time = 0)
        assertFalse(doc.undo())
        assertFalse(doc.clear())
        assertFalse(doc.begin(1f, 1f, 1))
        val snapshot = doc.snapshot()
        val point = snapshot.strokes.single().points.single()
        assertEquals(0f, point.x)
        assertEquals(1536f, point.y)
        doc.finish()
        val epoch = doc.editEpoch
        assertTrue(doc.undo())
        assertTrue(doc.isEmpty)
        assertTrue(doc.editEpoch > epoch)
        doc.begin(1f, 1f, 2)
        doc.finish()
        doc.clear()
        assertTrue(doc.isEmpty)
        assertEquals(1, point.timestampMs.compareTo(-1))
    }

    @Test
    fun viewportPreservesAspectRatio() {
        val portrait = ViewportTransform(screenWidth = 400f, screenHeight = 800f, bounds = DrawingBounds())
        assertEquals(256f, portrait.toLogicalX(200f) - portrait.toLogicalX(100f), .001f)
        assertEquals(256f, portrait.toLogicalY(200f) - portrait.toLogicalY(100f), .001f)
        assertTrue(portrait.toLogicalY(0f) < 0)
        assertTrue(portrait.toLogicalY(800f) > LOGICAL_SIZE)
        val doc = DrawingDocument()
        doc.begin(x = portrait.toLogicalX(0f), y = portrait.toLogicalY(0f), time = 0)
        doc.append(x = portrait.toLogicalX(400f), y = portrait.toLogicalY(800f), time = 1)
        doc.finish()
        val rotated = ViewportTransform(screenWidth = 800f, screenHeight = 400f, bounds = doc.bounds())
        val snapshot = doc.snapshot()
        snapshot.strokes.single().points.forEach { point ->
            val x = point.x * rotated.scale + rotated.offsetX
            val y = point.y * rotated.scale + rotated.offsetY
            assertTrue(x in 0f..800f && y in 0f..400f)
        }
    }

    @Test
    fun rapidAndInvalidStrokes() {
        val doc = DrawingDocument()
        assertFalse(doc.begin(x = Float.NaN, y = 0f, time = 0))
        repeat(100) { index ->
            doc.begin(x = index.toFloat(), y = 1f, time = index.toLong())
            doc.finish()
        }
        assertEquals(100, doc.snapshot().strokes.size)
        repeat(100) { assertTrue(doc.undo()) }
        assertFalse(doc.undo())
    }
}
