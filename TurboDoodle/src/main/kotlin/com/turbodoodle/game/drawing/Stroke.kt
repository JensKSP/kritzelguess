/*
 * Copyright (c) 2026 Jens Köhler <jens+turbodoodle@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package com.turbodoodle.game.drawing

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

const val LOGICAL_SIZE = 1024f

data class StrokePoint(val x: Float, val y: Float, val timestampMs: Long)

data class Stroke(val points: List<StrokePoint>, val width: Float)

data class DrawingSnapshot(val strokes: List<Stroke>, val revision: Long, val editEpoch: Long) {
    val isEmpty
        get() = strokes.all { it.points.isEmpty() }
}

/** Main-thread owned. UI reads live geometry; background readers receive a deep snapshot. */
class DrawingDocument(private val brushWidth: Float = 24f) {
    private val completed = mutableListOf<Stroke>()
    private var active: MutableList<StrokePoint>? = null
    private val mutableVersion = MutableStateFlow(0L)
    val version = mutableVersion.asStateFlow()
    // UI notifications include stroke completion; inference revisions only track ink/invalidation.
    var revision: Long = 0
        private set

    var editEpoch: Long = 0
        private set

    val hasActiveStroke
        get() = active != null

    val isEmpty
        get() = completed.isEmpty() && active.isNullOrEmpty()

    val canUndo
        get() = completed.isNotEmpty() && !hasActiveStroke

    private fun changed(inkChanged: Boolean = true) {
        if (inkChanged) revision++
        mutableVersion.value++
    }

    private fun point(x: Float, y: Float, time: Long) = StrokePoint(x, y, time)

    fun begin(x: Float, y: Float, time: Long): Boolean {
        if (hasActiveStroke || !x.isFinite() || !y.isFinite()) return false
        active = mutableListOf(point(x, y, time))
        changed()
        return true
    }

    fun append(x: Float, y: Float, time: Long): Boolean {
        val points = active ?: return false
        if (!x.isFinite() || !y.isFinite()) return false
        val next = point(x, y, time)
        if (points.last().x == next.x && points.last().y == next.y) return false
        points.add(next)
        changed()
        return true
    }

    /** Cancellation preserves ink, including a tap. */
    fun finish() {
        val points = active ?: return
        completed.add(Stroke(points.toList(), brushWidth))
        active = null
        changed(inkChanged = false)
    }

    fun undo(): Boolean {
        if (!canUndo) return false
        completed.removeAt(completed.lastIndex)
        invalidate()
        return true
    }

    fun clear(): Boolean {
        if (hasActiveStroke) return false
        completed.clear()
        invalidate()
        return true
    }

    fun reset() {
        active = null
        completed.clear()
        invalidate()
    }

    fun invalidate() {
        editEpoch++
        changed()
    }

    fun forEachStroke(block: (List<StrokePoint>, Float) -> Unit) {
        completed.forEach { block(it.points, it.width) }
        active?.let { block(it, brushWidth) }
    }

    fun bounds(): DrawingBounds = drawingBounds { block -> forEachStroke(block) }

    fun snapshot(): DrawingSnapshot {
        val strokes = mutableListOf<Stroke>()
        forEachStroke { points, width -> strokes.add(Stroke(points.toList(), width)) }
        return DrawingSnapshot(strokes.toList(), revision, editEpoch)
    }
}

/** Shared quadratic midpoint geometry for screen and bitmap renderers. */
interface StrokePath {
    fun move(x: Float, y: Float)

    fun quadratic(cx: Float, cy: Float, x: Float, y: Float)

    fun line(x: Float, y: Float)
}

fun traceStroke(points: List<StrokePoint>, path: StrokePath) {
    if (points.isEmpty()) return
    path.move(points.first().x, points.first().y)
    for (i in 1 until points.size) {
        val previous = points[i - 1]
        val current = points[i]
        path.quadratic(previous.x, previous.y, (previous.x + current.x) / 2, (previous.y + current.y) / 2)
    }
    path.line(points.last().x, points.last().y)
}

/** An aspect-independent world; touch bounds are clamped by the viewport, not to a square. */
data class DrawingBounds(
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

fun drawingBounds(strokes: ((List<StrokePoint>, Float) -> Unit) -> Unit): DrawingBounds {
    var left = 0f
    var top = 0f
    var right = LOGICAL_SIZE
    var bottom = LOGICAL_SIZE
    strokes { points, width ->
        points.forEach { p ->
            val margin = width / 2 + 1
            left = minOf(left, p.x - margin)
            top = minOf(top, p.y - margin)
            right = maxOf(right, p.x + margin)
            bottom = maxOf(bottom, p.y + margin)
        }
    }
    return DrawingBounds(left, top, right, bottom)
}

data class ViewportTransform(val screenWidth: Float, val screenHeight: Float, val bounds: DrawingBounds) {
    val scale = minOf(screenWidth / bounds.width, screenHeight / bounds.height).coerceAtLeast(.001f)
    val offsetX = (screenWidth - bounds.width * scale) / 2 - bounds.left * scale
    val offsetY = (screenHeight - bounds.height * scale) / 2 - bounds.top * scale

    fun logicalX(screenX: Float) = (screenX.coerceIn(0f, screenWidth) - offsetX) / scale

    fun logicalY(screenY: Float) = (screenY.coerceIn(0f, screenHeight) - offsetY) / scale
}
