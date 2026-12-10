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
import de.koehlerspeyer.games.kritzelguess.drawing.DrawingSnapshot
import de.koehlerspeyer.games.kritzelguess.drawing.Stroke
import de.koehlerspeyer.games.kritzelguess.game.GameViewModel
import kotlin.math.roundToLong
import org.json.JSONArray
import org.json.JSONObject

internal data class TraceProgress(val strokeIndex: Int, val frameCount: Int, val elapsedMs: Long)

/** Real touchscreen input, one finger stroke at a time; model inference keeps running between frames. */
internal class TouchReferencePlayer(private val game: GameViewModel, private val area: DrawingTraceArea) {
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
                if (isComplete && isDrawingCurrent()) SystemClock.sleep(PEN_LIFT_MS)
            }
        }
        return startedStrokes
    }

    fun report(): JSONObject =
        JSONObject()
            .put("input", "touchscreen")
            .put("strokeByStroke", true)
            .put("frameIntervalMs", FRAME_MS)
            .put("penLiftPauseMs", PEN_LIFT_MS)
            .put("speedDpPerSecond", SPEED_DP_PER_SECOND)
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
            )
        val downAt = SystemClock.uptimeMillis()
        var position = path.pointAt(0f)
        send(action = MotionEvent.ACTION_DOWN, position = position, downAt = downAt)
        var fraction = 0f
        try {
            while (fraction < 1f && isDrawingCurrent()) {
                SystemClock.sleep(FRAME_MS)
                if (isDrawingCurrent()) {
                    fraction = ((SystemClock.uptimeMillis() - downAt).toFloat() / path.durationMs).coerceAtMost(1f)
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
        const val FRAME_MS = 16L
        const val PEN_LIFT_MS = 180L
        const val SPEED_DP_PER_SECOND = 260f
    }
}

/** Travel by distance, not source point count: dense reference files must not become slow-motion strokes. */
internal class StrokeTimeline(private val points: List<Offset>, density: Float) {
    private val distances = points.zipWithNext { a, b -> (b - a).getDistance() }
    private val length = distances.sum()
    val durationMs =
        (length / density / TouchReferencePlayer.SPEED_DP_PER_SECOND * 1000)
            .roundToLong()
            .coerceIn(minimumValue = 120L, maximumValue = 4000L)

    init {
        require(points.isNotEmpty())
        require(density > 0)
    }

    fun pointAt(fraction: Float): Offset {
        var remaining = length * fraction.coerceIn(minimumValue = 0f, maximumValue = 1f)
        distances.forEachIndexed { index, distance ->
            if (distance > 0 && remaining <= distance) {
                return points[index] + (points[index + 1] - points[index]) * (remaining / distance)
            }
            remaining -= distance
        }
        return points.last()
    }
}
