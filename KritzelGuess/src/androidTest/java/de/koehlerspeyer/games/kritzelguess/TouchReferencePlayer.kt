/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess

import android.os.SystemClock
import android.view.InputDevice
import android.view.MotionEvent
import androidx.compose.ui.geometry.Offset
import androidx.test.platform.app.InstrumentationRegistry
import de.koehlerspeyer.games.kritzelguess.drawing.DrawingDocument
import de.koehlerspeyer.games.kritzelguess.drawing.DrawingSnapshot
import de.koehlerspeyer.games.kritzelguess.drawing.Stroke
import de.koehlerspeyer.games.kritzelguess.game.GameViewModel
import kotlin.math.roundToLong
import org.json.JSONArray
import org.json.JSONObject

internal data class TraceProgress(val strokeIndex: Int, val frameCount: Int, val elapsedMs: Long)

internal fun TraceProgress.evidence(document: DrawingDocument): JSONObject =
    JSONObject()
        .put("strokeIndex", strokeIndex)
        .put("frameCount", frameCount)
        .put("elapsedMs", elapsedMs)
        .put("hasActiveStroke", document.hasActiveStroke)
        .put("visibleStrokes", document.snapshot().strokes.size)

/** Real touchscreen input, one finger stroke at a time; model inference keeps running between frames. */
internal class TouchReferencePlayer(
    private val game: GameViewModel,
    private val area: DrawingTraceArea,
    private val isTimed: Boolean = false,
) {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val density = instrumentation.targetContext.resources.displayMetrics.density
    private val roundId = game.state.value.roundId
    private val sessionId = game.state.value.sessionId
    private val startedAtMs = SystemClock.uptimeMillis()
    private val strokes = JSONArray()
    private var startedStrokes = 0
    private var completedStrokes = 0
    private var frames = 0

    fun play(
        drawing: DrawingSnapshot,
        onFrame: ((TraceProgress) -> Unit)?,
        onProgress: (Int) -> Unit,
    ): Int {
        drawing.strokes.forEachIndexed { index, stroke ->
            if (isTimed && isDrawingCurrent()) {
                val wait = stroke.points.first().timestampMs - elapsedMs()
                if (wait > 0) SystemClock.sleep(wait)
            }
            if (isDrawingCurrent()) {
                val start = elapsedMs()
                startedStrokes++
                val isComplete = drawStroke(stroke = stroke, index = index, onFrame = onFrame)
                if (isComplete) completedStrokes++
                strokes.put(
                    JSONObject()
                        .put("index", index)
                        .put("downMs", start)
                        .put("upMs", elapsedMs())
                        .put("completed", isComplete),
                )
                onProgress(startedStrokes)
                if (!isTimed && isComplete && isDrawingCurrent()) SystemClock.sleep(PEN_LIFT_MS)
            }
        }
        return startedStrokes
    }

    fun report(): JSONObject =
        JSONObject()
            .put("input", "touchscreen")
            .put("strokeByStroke", true)
            .put("frameIntervalMs", if (isTimed) AUTHORED_FRAME_MS else FRAME_MS)
            .put("timing", if (isTimed) "authored" else "distance")
            .apply {
                if (!isTimed) {
                    put("penLiftPauseMs", PEN_LIFT_MS)
                    put("speedDpPerSecond", SPEED_DP_PER_SECOND)
                }
            }
            .put("startedStrokes", startedStrokes)
            .put("completedStrokes", completedStrokes)
            .put("deliveredFrames", frames)
            .put("elapsedMs", elapsedMs())
            .put("stopPhase", game.state.value.phase.name)
            .put("strokes", strokes)

    private fun drawStroke(stroke: Stroke, index: Int, onFrame: ((TraceProgress) -> Unit)?): Boolean {
        val path =
            StrokeTimeline(
                stroke.points.map { point ->
                    Offset(
                        x = area.canvas.left + point.x * area.viewport.scale + area.viewport.offsetX,
                        y = area.canvas.top + point.y * area.viewport.scale + area.viewport.offsetY,
                    )
                },
                density,
                if (isTimed) stroke.points.map { it.timestampMs } else null,
            )
        val downAt = SystemClock.uptimeMillis()
        var position = path.pointAt(0f)
        send(action = MotionEvent.ACTION_DOWN, position = position, downAt = downAt)
        var fraction = 0f
        var sentAt = downAt
        var pathTimeMs = 0L
        try {
            while (fraction < 1f && isDrawingCurrent()) {
                // Synchronous dispatch and rendering already consume part of an authored frame.
                val wait = if (isTimed) sentAt + AUTHORED_FRAME_MS - SystemClock.uptimeMillis() else FRAME_MS
                if (wait > 0) SystemClock.sleep(wait)
                if (isDrawingCurrent()) {
                    sentAt = SystemClock.uptimeMillis()
                    // Recover gradually from a busy frame instead of cutting across the next corner.
                    pathTimeMs =
                        if (isTimed) minOf(a = sentAt - downAt, b = pathTimeMs + MAX_STEP_MS) else sentAt - downAt
                    fraction = (pathTimeMs.toFloat() / path.durationMs).coerceAtMost(1f)
                    position = path.pointAt(fraction)
                    send(action = MotionEvent.ACTION_MOVE, position = position, downAt = downAt)
                    frames++
                    onFrame?.invoke(TraceProgress(strokeIndex = index, frameCount = frames, elapsedMs = elapsedMs()))
                }
            }
        } finally {
            send(action = MotionEvent.ACTION_UP, position = position, downAt = downAt)
        }
        return fraction == 1f
    }

    private fun send(action: Int, position: Offset, downAt: Long) {
        val event = MotionEvent.obtain(downAt, SystemClock.uptimeMillis(), action, position.x, position.y, 0)
        try {
            event.source = InputDevice.SOURCE_TOUCHSCREEN
            instrumentation.sendPointerSync(event)
        } finally {
            event.recycle()
        }
    }

    private fun isDrawingCurrent(): Boolean =
        game.state.value.let {
            it.isDrawingEnabled && it.roundId == roundId && it.sessionId == sessionId
        }

    private fun elapsedMs(): Long = SystemClock.uptimeMillis() - startedAtMs

    companion object {
        const val AUTHORED_FRAME_MS = 22L
        const val MAX_STEP_MS = 32L
        const val FRAME_MS = 16L
        const val PEN_LIFT_MS = 180L
        const val SPEED_DP_PER_SECOND = 260f
    }
}

/** Travel by distance for bundled references, or by the supplied time between successive pen positions. */
internal class StrokeTimeline(private val points: List<Offset>, density: Float, timestamps: List<Long>? = null) {
    private val weights =
        timestamps?.zipWithNext { a, b -> (b - a).toFloat() } ?: points.zipWithNext { a, b -> (b - a).getDistance() }
    private val length = weights.sum()
    val durationMs =
        if (timestamps != null) {
            length.roundToLong()
        } else {
            (length / density / TouchReferencePlayer.SPEED_DP_PER_SECOND * 1000)
                .roundToLong()
                .coerceIn(minimumValue = 120L, maximumValue = 4000L)
        }

    init {
        require(points.isNotEmpty())
        require(density > 0)
        require(timestamps == null || timestamps.size == points.size && points.size >= 2 && weights.all { it > 0 })
    }

    fun pointAt(fraction: Float): Offset {
        var remaining = length * fraction.coerceIn(minimumValue = 0f, maximumValue = 1f)
        weights.forEachIndexed { index, distance ->
            if (distance > 0 && remaining <= distance) {
                return points[index] + (points[index + 1] - points[index]) * (remaining / distance)
            }
            remaining -= distance
        }
        return points.last()
    }
}
