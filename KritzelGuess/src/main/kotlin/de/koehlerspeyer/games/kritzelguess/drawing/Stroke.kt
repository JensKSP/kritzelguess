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

internal data class DrawingSnapshot(
    val strokes: List<Stroke>,
    val revision: Long,
    val editEpoch: Long,
    /** How many of the last strokes undo can take back one by one. What came before, the eraser has changed since. */
    val penStrokes: Int = strokes.size,
) {
    val isEmpty
        get() = strokes.all { it.points.isEmpty() }
}

/** Main-thread owned. UI reads live geometry; background readers receive a deep snapshot. */
@Suppress("TooManyFunctions") // One owner serializes drawing, editing and checkpoint restoration.
internal class DrawingDocument(private val brushWidth: Float = 24f) {
    private val completed = mutableListOf<Stroke>()
    private val active = mutableListOf<StrokePoint>()

    // One entry for each thing that undo takes back: null for a stroke, or the strokes from before the eraser came.
    private val steps = mutableListOf<List<Stroke>?>()
    private var rub: Rub? = null

    private val mutableInkReturns = MutableStateFlow(0)
    /** Counts how often undo has brought ink back to blank paper. The screen may not show the place where it was. */
    val inkReturns = mutableInkReturns.asStateFlow()

    /** The finger rubs out instead of drawing. */
    var isEraser = false
        private set

    /** Where the eraser is on the paper now. */
    val eraserSpot
        get() = rub?.spot

    private val mutableVersion = MutableStateFlow(0L)
    val version = mutableVersion.asStateFlow()
    // UI notifications include stroke completion; inference revisions only track ink/invalidation.
    var revision: Long = 0
        private set

    var editEpoch: Long = 0
        private set

    internal val replayCapture = DrawingReplayCapture(brushWidth) { changed(inkChanged = false) }

    /** The pen or the eraser is on the paper. */
    val hasActiveStroke
        get() = active.isNotEmpty() || rub != null

    val isEmpty
        get() = completed.isEmpty() && active.isEmpty()

    /** The finished strokes. The stroke under the pen does not count yet. */
    val strokeCount
        get() = completed.size

    /** There is something to take back, as soon as the pen lifts. */
    val hasSteps
        get() = steps.isNotEmpty()

    val isUndoAvailable
        get() = hasSteps && !hasActiveStroke

    private fun changed(inkChanged: Boolean = true) {
        if (inkChanged) revision++
        mutableVersion.value++
    }

    /** Switches between the pen and the eraser. Blank paper has nothing to rub out. */
    fun selectEraser(isSelected: Boolean) {
        if (hasActiveStroke) return
        isEraser = isSelected && !isEmpty
        changed(inkChanged = false)
    }

    /** Puts down the pen or the eraser. Returns true if that changes the ink. */
    fun begin(x: Float, y: Float, time: Long): Boolean {
        if (hasActiveStroke || !x.isFinite() || !y.isFinite()) return false
        return if (isEraser) {
            rubTo(PaperSpot(x = x, y = y), before = completed.toList())
        } else {
            active.add(StrokePoint(x = x, y = y, timestampMs = time))
            replayCapture.recorder?.begin(x = x, y = y)
            changed()
            true
        }
    }

    private fun rubTo(spot: PaperSpot, before: List<Stroke>): Boolean {
        val from = rub?.spot ?: spot
        val rest = completed.rubbed(from = from, to = spot)
        val isChanged = rest != completed
        rub = Rub(before, spot)
        if (isChanged) {
            completed.clear()
            completed.addAll(rest)
            replayCapture.recorder?.run { erased.changed(before = before, rest = rest, from = from, to = spot) }
            invalidate()
        } else {
            // Only the eraser itself has moved.
            changed(inkChanged = false)
        }
        return isChanged
    }

    /** Returns true if the pen or the eraser has changed the ink on its way there. */
    fun append(x: Float, y: Float, time: Long): Boolean {
        if (!x.isFinite() || !y.isFinite()) return false
        val current = rub
        return if (current == null) draw(x, y, time) else rubTo(PaperSpot(x = x, y = y), current.before)
    }

    private fun draw(x: Float, y: Float, time: Long): Boolean {
        val previous = active.lastOrNull()
        val isNew = previous != null && (previous.x != x || previous.y != y)
        if (isNew) {
            active.add(StrokePoint(x = x, y = y, timestampMs = time))
            replayCapture.recorder?.point(x = x, y = y)
            changed()
        }
        return isNew
    }

    /** Cancellation preserves ink, including a tap. */
    fun finish() {
        if (!hasActiveStroke) return
        val before = rub?.before
        if (before != null) {
            finishRub(before)
            return
        }
        completed.add(Stroke(active.toList(), brushWidth))
        steps += null
        active.clear()
        replayCapture.recorder?.end()
        changed(inkChanged = false)
    }

    private fun finishRub(before: List<Stroke>) {
        rub = null
        if (before != completed) {
            steps += before
            replayCapture.recorder?.run {
                replace(old = before, new = completed.toList(), atMs = erased.lifted())
            }
        }
        // Whoever has rubbed out everything wants to draw again.
        if (isEmpty) isEraser = false
        changed(inkChanged = false)
    }

    /** Takes back the last stroke, or brings back what the eraser has rubbed out last. */
    fun undo(): Boolean {
        if (!isUndoAvailable) return false
        val before = steps.removeAt(steps.lastIndex)
        if (before == null) {
            completed.removeAt(completed.lastIndex)
            replayCapture.recorder?.undo()
        } else {
            val isBlank = isEmpty
            replayCapture.recorder?.replace(old = completed.toList(), new = before)
            completed.clear()
            completed.addAll(before)
            if (isBlank) mutableInkReturns.value++
        }
        if (isEmpty) isEraser = false
        invalidate()
        return true
    }

    fun clear(): Boolean {
        if (hasActiveStroke) return false
        completed.clear()
        steps.clear()
        isEraser = false
        replayCapture.recorder?.clear()
        invalidate()
        return true
    }

    fun reset() {
        stopRecording()
        active.clear()
        completed.clear()
        steps.clear()
        rub = null
        isEraser = false
        invalidate()
    }

    /**
     * Recovered ink is completed; pending inference and pointer gestures never cross a process restart. Undo goes back
     * to the last use of the eraser, because the ink from before it is not kept.
     */
    fun restore(snapshot: DrawingSnapshot) {
        reset()
        completed.addAll(snapshot.strokes)
        repeat(snapshot.penStrokes) { steps += null }
        invalidate()
    }

    fun invalidate() {
        editEpoch++
        changed()
    }

    fun forEachStroke(block: (List<StrokePoint>, Float) -> Unit) {
        completed.forEach { block(it.points, it.width) }
        if (active.isNotEmpty()) block(active, brushWidth)
    }

    fun bounds(): DrawingBounds = drawingBounds { block -> forEachStroke(block) }

    fun snapshot(): DrawingSnapshot {
        val strokes = mutableListOf<Stroke>()
        forEachStroke { points, width -> strokes.add(Stroke(points.toList(), width)) }
        return DrawingSnapshot(
            strokes = strokes.toList(),
            revision = revision,
            editEpoch = editEpoch,
            penStrokes = penStrokes(),
        )
    }

    private fun penStrokes(): Int {
        val finished = if (rub == null) steps.asReversed().takeWhile { it == null }.size else 0
        return finished + if (active.isEmpty()) 0 else 1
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
