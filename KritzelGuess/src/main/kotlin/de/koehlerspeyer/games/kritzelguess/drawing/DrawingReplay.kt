/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.drawing

import kotlin.math.abs

internal object DrawingReplayLimits {
    const val MAX_BYTES = 2 * 1024 * 1024
    const val MAX_POINTS = 100_000
    const val MAX_EVENTS = 120_000
    const val CHUNK_BYTES = 8 * 1024
    const val MAX_DURATION_MS = 120_000L
    const val MAX_COORDINATE = 1_000_000f
}

internal enum class DrawingReplayEventType {
    BEGIN,
    POINT,
    END,
    UNDO,
    CLEAR,
    LOCK,
}

internal data class DrawingReplayEvent(
    val type: DrawingReplayEventType,
    val timeMs: Long,
    val strokeId: Int = 0,
    val x: Float = 0f,
    val y: Float = 0f,
)

internal data class DrawingReplay(
    val bounds: DrawingBounds,
    val brushWidth: Float,
    val durationMs: Long,
    val events: List<DrawingReplayEvent>,
    val isIncomplete: Boolean = false,
)

/** Records only while explicitly enabled; drawing itself remains independent of replay limits. */
internal class DrawingReplayRecorder(
    private val startedAtMs: Long,
    private val clock: () -> Long,
    private val brushWidth: Float,
    private var bounds: DrawingBounds,
) {
    private val events = mutableListOf<DrawingReplayEvent>()
    private val completed = mutableListOf<Int>()
    private var nextId = 1
    private var activeId = 0
    private var points = 0
    private var estimatedBytes = REPLAY_HEADER_BYTES
    private var lastTimeMs = 0L

    // When the recording ran out of room.
    private var incompleteAtMs: Long? = null
    private var isLocked = false
    private var finished: DrawingReplay? = null

    // The moment of a change that is recorded later.
    private var changedAtMs: Long? = null

    private val nowMs: Long
        get() = changedAtMs ?: relative(clock())

    private val isIncomplete: Boolean
        get() = incompleteAtMs != null

    val erased = ErasedInkHistory(clock)

    val isFinished: Boolean
        get() = finished != null

    fun begin(x: Float, y: Float) {
        if (isIncomplete || isLocked) return
        activeId = nextId++
        point(type = DrawingReplayEventType.BEGIN, x = x, y = y)
    }

    fun point(x: Float, y: Float) = point(type = DrawingReplayEventType.POINT, x = x, y = y)

    private fun point(type: DrawingReplayEventType, x: Float, y: Float) {
        if (
            points >= DrawingReplayLimits.MAX_POINTS ||
                abs(x) > DrawingReplayLimits.MAX_COORDINATE - LOGICAL_SIZE ||
                abs(y) > DrawingReplayLimits.MAX_COORDINATE - LOGICAL_SIZE
        ) {
            incompleteAtMs = incompleteAtMs ?: nowMs
        }
        if (isIncomplete || isLocked) return
        points++
        val margin = brushWidth / 2 + 1
        bounds =
            DrawingBounds(
                left = minOf(a = bounds.left, b = x - margin),
                top = minOf(a = bounds.top, b = y - margin),
                right = maxOf(a = bounds.right, b = x + margin),
                bottom = maxOf(a = bounds.bottom, b = y + margin),
            )
        append(event = DrawingReplayEvent(type = type, timeMs = nowMs, strokeId = activeId, x = x, y = y))
    }

    fun end() {
        if (isIncomplete || isLocked) return
        if (activeId == 0) return
        append(
            event = DrawingReplayEvent(type = DrawingReplayEventType.END, timeMs = nowMs, strokeId = activeId),
        )
        completed += activeId
        activeId = 0
    }

    fun undo() {
        if (isIncomplete || isLocked) return
        val id = completed.removeLastOrNull() ?: return
        append(
            event = DrawingReplayEvent(type = DrawingReplayEventType.UNDO, timeMs = nowMs, strokeId = id),
        )
    }

    /**
     * The eraser has turned the [old] strokes into the [new] ones, or undo the other way round. The replay takes back
     * and redraws them in one moment with the events it always had, so devices with an older version can show it. The
     * moment is [atMs], but never before the last event.
     */
    fun replace(old: List<Stroke>, new: List<Stroke>, atMs: Long = clock()) {
        changedAtMs = (atMs - startedAtMs).coerceAtLeast(events.lastOrNull()?.timeMs ?: 0)
        val kept = old.zip(new).takeWhile { (before, after) -> before === after }.size
        repeat(old.size - kept) { undo() }
        new.drop(kept).forEach { stroke ->
            stroke.points.forEachIndexed { index, point ->
                if (index == 0) begin(x = point.x, y = point.y) else point(x = point.x, y = point.y)
            }
            end()
        }
        changedAtMs = null
    }

    fun clear() {
        if (isIncomplete || isLocked) return
        append(event = DrawingReplayEvent(type = DrawingReplayEventType.CLEAR, timeMs = nowMs))
        completed.clear()
        activeId = 0
    }

    fun snapshot(endedAtMs: Long = clock()): DrawingReplay {
        val end = DrawingReplayLimits.MAX_DURATION_MS
        val isInTime = events.lastOrNull()?.let { it.timeMs > end } != true
        return finished
            ?: DrawingReplay(
                bounds = bounds,
                brushWidth = brushWidth,
                durationMs = relative(endedAtMs).coerceAtMost(end),
                events =
                    if (isInTime) events.toList() else events.map { it.copy(timeMs = minOf(a = it.timeMs, b = end)) },
                isIncomplete = isIncomplete,
            )
    }

    fun finish(endedAtMs: Long): DrawingReplay {
        finished?.let {
            return it
        }
        val duration =
            (endedAtMs - startedAtMs).coerceIn(minimumValue = 0L, maximumValue = DrawingReplayLimits.MAX_DURATION_MS)
        // A terminal callback may finish its stroke after the shared deadline. The replay still
        // stops at the deadline, rather than turning callback delivery delay into drawing time.
        while (events.lastOrNull()?.let { it.timeMs > duration } == true) events.removeAt(events.lastIndex)
        incompleteAtMs = incompleteAtMs?.takeIf { it <= duration }
        points = events.count { it.type == DrawingReplayEventType.BEGIN || it.type == DrawingReplayEventType.POINT }
        estimatedBytes = REPLAY_HEADER_BYTES + events.size * MAX_EVENT_BYTES
        erased.cutAt(startedAtMs + duration)?.let { ink ->
            completed.clear()
            completed += events.finishedStrokes()
            replace(old = ink.before, new = ink.rest, atMs = ink.changedAtMs)
        }
        erased.forget()
        lastTimeMs = duration
        append(event = DrawingReplayEvent(type = DrawingReplayEventType.LOCK, timeMs = duration))
        isLocked = true
        return DrawingReplay(
                bounds = bounds,
                brushWidth = brushWidth,
                durationMs = duration,
                events = events.toList(),
                isIncomplete = isIncomplete,
            )
            .also { finished = it }
    }

    // It may pass the longest duration, so that finish can tell what came too late.
    private fun relative(time: Long): Long {
        lastTimeMs = maxOf(a = lastTimeMs, b = time - startedAtMs)
        return lastTimeMs
    }

    private fun append(event: DrawingReplayEvent) {
        if (isLocked || isIncomplete) return
        // A conservative bound includes a full time varint, stroke ID and two coordinates.
        if (
            events.size >= DrawingReplayLimits.MAX_EVENTS ||
                estimatedBytes + MAX_EVENT_BYTES > DrawingReplayLimits.MAX_BYTES
        ) {
            incompleteAtMs = event.timeMs
            return
        }
        events += event
        estimatedBytes += MAX_EVENT_BYTES
    }

    private companion object {
        const val REPLAY_HEADER_BYTES = 40
        const val MAX_EVENT_BYTES = 19
    }
}

// The strokes that these events leave on the paper.
private fun List<DrawingReplayEvent>.finishedStrokes(): List<Int> =
    fold(emptyList()) { ids, event ->
        when (event.type) {
            DrawingReplayEventType.END -> ids + event.strokeId
            DrawingReplayEventType.UNDO -> ids - event.strokeId
            DrawingReplayEventType.CLEAR -> emptyList()
            DrawingReplayEventType.BEGIN,
            DrawingReplayEventType.POINT,
            DrawingReplayEventType.LOCK -> ids
        }
    }

internal data class ReplayStroke(val id: Int, val points: MutableList<DrawingReplayEvent>)

/** Incremental playback makes long, single-stroke drawings linear in the event count. */
internal class DrawingReplayPlayer(private val replay: DrawingReplay) {
    private val strokes = linkedMapOf<Int, ReplayStroke>()
    private var index = 0
    private var timeMs = -1L
    private var activeId = 0

    val visibleStrokes: Collection<ReplayStroke>
        get() = strokes.values

    fun advanceTo(targetMs: Long) {
        val target = targetMs.coerceIn(minimumValue = 0L, maximumValue = replay.durationMs)
        if (target < timeMs) {
            strokes.clear()
            index = 0
            activeId = 0
        }
        while (index < replay.events.size && replay.events[index].timeMs <= target) {
            apply(replay.events[index++])
        }
        timeMs = target
    }

    private fun apply(event: DrawingReplayEvent) {
        when (event.type) {
            DrawingReplayEventType.BEGIN -> {
                activeId = event.strokeId
                strokes[activeId] = ReplayStroke(activeId, mutableListOf(event))
            }
            DrawingReplayEventType.POINT -> {
                strokes[activeId]?.run { points.add(event) }
            }
            DrawingReplayEventType.END -> {
                activeId = 0
            }
            DrawingReplayEventType.UNDO -> {
                strokes.remove(event.strokeId)
            }
            DrawingReplayEventType.CLEAR -> {
                strokes.clear()
                activeId = 0
            }
            DrawingReplayEventType.LOCK -> {
                activeId = 0
            }
        }
    }
}
