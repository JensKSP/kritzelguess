/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.drawing

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

internal const val LOGICAL_SIZE = 1024f

internal data class StrokePoint(val x: Float, val y: Float, val timestampMs: Long)

internal data class Stroke(val points: List<StrokePoint>, val width: Float)

internal data class DrawingSnapshot(val strokes: List<Stroke>, val revision: Long, val editEpoch: Long) {
    val isEmpty
        get() = strokes.all { it.points.isEmpty() }
}

/** Main-thread owned. UI reads live geometry; background readers receive a deep snapshot. */
@Suppress("TooManyFunctions") // One owner serializes drawing, editing and checkpoint restoration.
internal class DrawingDocument(private val brushWidth: Float = 24f) {
    private val completed = mutableListOf<Stroke>()
    private val active = mutableListOf<StrokePoint>()
    private val mutableVersion = MutableStateFlow(0L)
    val version = mutableVersion.asStateFlow()
    // UI notifications include stroke completion; inference revisions only track ink/invalidation.
    var revision: Long = 0
        private set

    var editEpoch: Long = 0
        private set

    internal val replayCapture = DrawingReplayCapture(brushWidth) { changed(inkChanged = false) }

    val hasActiveStroke
        get() = active.isNotEmpty()

    val isEmpty
        get() = completed.isEmpty() && active.isEmpty()

    /** The finished strokes, which undo removes one by one. The stroke under the pen does not count yet. */
    val strokeCount
        get() = completed.size

    val isUndoAvailable
        get() = completed.isNotEmpty() && !hasActiveStroke

    private fun changed(inkChanged: Boolean = true) {
        if (inkChanged) revision++
        mutableVersion.value++
    }

    fun begin(x: Float, y: Float, time: Long): Boolean {
        if (hasActiveStroke || !x.isFinite() || !y.isFinite()) return false
        active.add(StrokePoint(x = x, y = y, timestampMs = time))
        replayCapture.recorder?.begin(x = x, y = y)
        changed()
        return true
    }

    fun append(x: Float, y: Float, time: Long): Boolean {
        val previous = active.lastOrNull()
        if (previous == null || !x.isFinite() || !y.isFinite()) return false
        return if (previous.x == x && previous.y == y) {
            false
        } else {
            active.add(StrokePoint(x = x, y = y, timestampMs = time))
            replayCapture.recorder?.point(x = x, y = y)
            changed()
            true
        }
    }

    /** Cancellation preserves ink, including a tap. */
    fun finish() {
        if (!hasActiveStroke) return
        completed.add(Stroke(active.toList(), brushWidth))
        active.clear()
        replayCapture.recorder?.end()
        changed(inkChanged = false)
    }

    fun undo(): Boolean {
        if (!isUndoAvailable) return false
        completed.removeAt(completed.lastIndex)
        replayCapture.recorder?.undo()
        invalidate()
        return true
    }

    fun clear(): Boolean {
        if (hasActiveStroke) return false
        completed.clear()
        replayCapture.recorder?.clear()
        invalidate()
        return true
    }

    fun reset() {
        stopRecording()
        active.clear()
        completed.clear()
        invalidate()
    }

    /** Recovered ink is completed; pending inference and pointer gestures never cross a process restart. */
    fun restore(snapshot: DrawingSnapshot) {
        reset()
        completed.addAll(snapshot.strokes)
        invalidate()
    }

    fun invalidate() {
        editEpoch++
        changed()
    }

    fun forEachStroke(block: (List<StrokePoint>, Float) -> Unit) {
        completed.forEach { block(it.points, it.width) }
        if (hasActiveStroke) block(active, brushWidth)
    }

    fun bounds(): DrawingBounds = drawingBounds { block -> forEachStroke(block) }

    fun snapshot(): DrawingSnapshot {
        val strokes = mutableListOf<Stroke>()
        forEachStroke { points, width -> strokes.add(Stroke(points.toList(), width)) }
        return DrawingSnapshot(strokes.toList(), revision, editEpoch)
    }
}

/** Shared quadratic midpoint geometry for screen and bitmap renderers. */
internal interface StrokePath {
    fun move(x: Float, y: Float)

    fun quadratic(cx: Float, cy: Float, x: Float, y: Float)

    fun line(x: Float, y: Float)
}

internal fun traceStroke(points: List<StrokePoint>, path: StrokePath) {
    if (points.isEmpty()) return
    path.move(x = points.first().x, y = points.first().y)
    for (i in 1 until points.size) {
        val previous = points[i - 1]
        val current = points[i]
        path.quadratic(
            cx = previous.x,
            cy = previous.y,
            x = (previous.x + current.x) / 2,
            y = (previous.y + current.y) / 2,
        )
    }
    path.line(x = points.last().x, y = points.last().y)
}

/** An aspect-independent world; touch bounds are clamped by the viewport, not to a square. */
internal data class DrawingBounds(
    val left: Float = 0f,
    val top: Float = 0f,
    val right: Float = LOGICAL_SIZE,
    val bottom: Float = LOGICAL_SIZE,
) {
    val width
        get() = right - left

    val height
        get() = bottom - top
}

internal fun drawingBounds(strokes: ((List<StrokePoint>, Float) -> Unit) -> Unit): DrawingBounds {
    var left = 0f
    var top = 0f
    var right = LOGICAL_SIZE
    var bottom = LOGICAL_SIZE
    strokes { points, width ->
        points.forEach { p ->
            val margin = width / 2 + 1
            left = minOf(a = left, b = p.x - margin)
            top = minOf(a = top, b = p.y - margin)
            right = maxOf(a = right, b = p.x + margin)
            bottom = maxOf(a = bottom, b = p.y + margin)
        }
    }
    return DrawingBounds(left = left, top = top, right = right, bottom = bottom)
}

internal data class ViewportTransform(val screenWidth: Float, val screenHeight: Float, val bounds: DrawingBounds) {
    val scale = minOf(a = screenWidth / bounds.width, b = screenHeight / bounds.height).coerceAtLeast(.001f)
    val offsetX = (screenWidth - bounds.width * scale) / 2 - bounds.left * scale
    val offsetY = (screenHeight - bounds.height * scale) / 2 - bounds.top * scale

    fun toLogicalX(screenX: Float) = (screenX.coerceIn(minimumValue = 0f, maximumValue = screenWidth) - offsetX) / scale

    fun toLogicalY(screenY: Float) =
        (screenY.coerceIn(minimumValue = 0f, maximumValue = screenHeight) - offsetY) / scale
}
