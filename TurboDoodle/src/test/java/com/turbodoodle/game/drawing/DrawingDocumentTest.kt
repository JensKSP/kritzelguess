/*
 * Copyright (c) 2026 Jens Köhler <jens+turbodoodle@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package com.turbodoodle.game.drawing

import org.junit.Assert.*
import org.junit.Test

class DrawingDocumentTest {
    @Test
    fun finishingNotifiesControlsWithoutChangingInferenceSnapshot() {
        val doc = DrawingDocument()
        doc.begin(10f, 20f, 0)
        val snapshot = doc.snapshot()
        val uiVersion = doc.version.value
        assertFalse(doc.canUndo)
        doc.finish()
        assertEquals(snapshot, doc.snapshot())
        assertTrue(doc.version.value > uiVersion)
        assertTrue(doc.canUndo)
        assertFalse(doc.hasActiveStroke)
        val finishedVersion = doc.version.value
        doc.finish()
        assertEquals(finishedVersion, doc.version.value)
    }

    @Test
    fun snapshotsAreDeepAndTapCancellationPreservesInk() {
        val doc = DrawingDocument()
        doc.begin(10f, 20f, 1)
        val captured = doc.snapshot()
        doc.append(30f, 40f, 2)
        doc.finish()
        assertEquals(1, captured.strokes.single().points.size)
        assertEquals(2, doc.snapshot().strokes.single().points.size)
        doc.begin(50f, 60f, 3)
        doc.finish()
        assertEquals(1, doc.snapshot().strokes.last().points.size)
        assertFalse(doc.hasActiveStroke)
    }

    @Test
    fun edgeClampingActiveControlsUndoAndClear() {
        val doc = DrawingDocument()
        val viewport = ViewportTransform(400f, 800f, DrawingBounds())
        doc.begin(viewport.logicalX(-10f), viewport.logicalY(2000f), 0)
        assertFalse(doc.undo())
        assertFalse(doc.clear())
        assertFalse(doc.begin(1f, 1f, 1))
        val point = doc.snapshot().strokes.single().points.single()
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
    fun viewportUsesWholeRectangleAndNeverStretchesInk() {
        val portrait = ViewportTransform(400f, 800f, DrawingBounds())
        assertEquals(256f, portrait.logicalX(200f) - portrait.logicalX(100f), .001f)
        assertEquals(256f, portrait.logicalY(200f) - portrait.logicalY(100f), .001f)
        assertTrue(portrait.logicalY(0f) < 0)
        assertTrue(portrait.logicalY(800f) > LOGICAL_SIZE)
        val doc = DrawingDocument()
        doc.begin(portrait.logicalX(0f), portrait.logicalY(0f), 0)
        doc.append(portrait.logicalX(400f), portrait.logicalY(800f), 1)
        doc.finish()
        val rotated = ViewportTransform(800f, 400f, doc.bounds())
        doc.snapshot().strokes.single().points.forEach {
            val x = it.x * rotated.scale + rotated.offsetX
            val y = it.y * rotated.scale + rotated.offsetY
            assertTrue(x in 0f..800f && y in 0f..400f)
        }
    }

    @Test
    fun rapidStrokesAndInvalidCoordinates() {
        val doc = DrawingDocument()
        assertFalse(doc.begin(Float.NaN, 0f, 0))
        repeat(100) {
            doc.begin(it.toFloat(), 1f, it.toLong())
            doc.finish()
        }
        assertEquals(100, doc.snapshot().strokes.size)
        repeat(100) { assertTrue(doc.undo()) }
        assertFalse(doc.undo())
    }
}
