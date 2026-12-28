/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.drawing

import kotlin.math.hypot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

/** The eraser on the paper: what it takes away, what undo brings back and what the replay shows of it. */
class EraserTest {
    private var now = 0L
    private val document = DrawingDocument()

    @Test
    fun splitsTheLineItCrosses() {
        line(y = 100f)
        line(y = 500f)
        val untouched = document.snapshot().strokes.last()
        rub(300f to 50f, 300f to 150f)
        val (left, right, other) = document.snapshot().strokes
        assertEquals(100f, left.points.first().x)
        assertEquals(300f - ERASER_RADIUS, left.points.last().x, EDGE_ACCURACY)
        assertEquals(300f + ERASER_RADIUS, right.points.first().x, EDGE_ACCURACY)
        assertEquals(500f, right.points.last().x)
        assertEquals(untouched, other)
    }

    @Test
    fun fastRubLeavesNothingBehind() {
        line(y = 100f)
        rub(50f to 100f, 550f to 100f)
        assertTrue(document.isEmpty)
        assertFalse("whoever has rubbed out everything draws again", document.isEraser)
    }

    @Test
    fun takesDotsAndLeavesNoCrumbs() {
        dot(x = 300f, y = 300f)
        dot(x = 600f, y = 300f)
        // The line sticks out by less than a crumb's length.
        stroke(300f to 340f, 300f + ERASER_RADIUS + 2f to 300f)
        rub(300f to 300f)
        val rest = document.snapshot().strokes.single()
        assertEquals(600f, rest.points.single().x)
    }

    @Test
    fun besideTheInkNothingHappens() {
        line(y = 100f)
        val before = document.snapshot()
        document.selectEraser(true)
        assertFalse(document.begin(x = 300f, y = 400f, time = now))
        assertEquals(PaperSpot(x = 300f, y = 400f), document.eraserSpot)
        document.finish()
        assertEquals(before, document.snapshot())
        assertTrue(document.undo())
        assertTrue("undo takes back the line, not the empty rub", document.isEmpty)
    }

    @Test
    fun undoBringsBackOneWholeRub() {
        line(y = 100f)
        line(y = 200f)
        val before = document.snapshot().strokes
        rub(300f to 50f, 300f to 150f, 300f to 250f)
        assertEquals(4, document.strokeCount)
        assertTrue(document.undo())
        assertEquals(before, document.snapshot().strokes)
        repeat(2) { assertTrue(document.undo()) }
        assertFalse(document.undo())
    }

    // The ink rounds the corner between points that are far apart, so it lies beside them.
    @Test
    fun rubsWhereTheInkIs() {
        fun corner() = stroke(100f to 100f, 580f to 100f, 580f to 580f)
        corner()
        rub(520f to 160f)
        assertEquals(2, document.strokeCount)
        document.reset()
        corner()
        rub(580f to 100f)
        assertEquals("no ink reaches the point itself", 1, document.strokeCount)
    }

    @Test
    fun keepsTheShapeOfTheCurve() {
        val corner = listOf(100f to 100f, 580f to 100f, 580f to 580f).map { (x, y) -> StrokePoint(x, y, 0) }
        val drawn = corner.asDrawn()
        assertEquals(corner.first(), drawn.first())
        assertEquals(corner.last(), drawn.last())
        // The curve passes here, halfway around the corner. A straight line has no other way between two points.
        val (x, y) = 520f to 160f
        val detour =
            drawn.zipWithNext().minOf { (start, end) ->
                hypot(x = start.x - x, y = start.y - y) + hypot(x = end.x - x, y = end.y - y) -
                    hypot(x = end.x - start.x, y = end.y - start.y)
            }
        assertTrue("$detour", detour < 1f)
        assertSame("close points follow the ink already", drawn, drawn.asDrawn())
        val straight = List(5) { StrokePoint(x = it * 300f, y = 0f, timestampMs = 0) }
        assertSame(straight, straight.asDrawn())
    }

    @Test
    fun undoReportsInkOnBlankPaper() {
        line(y = 100f)
        line(y = 500f)
        rub(300f to 50f, 300f to 150f)
        document.undo()
        assertEquals("the paper was not blank", 0, document.inkReturns.value)
        rub(50f to 100f, 550f to 100f)
        rub(50f to 500f, 550f to 500f)
        assertTrue(document.isEmpty)
        document.undo()
        assertEquals(1, document.inkReturns.value)
        assertEquals(1, document.strokeCount)
    }

    @Test
    fun reopenedDrawingKeepsItsUndo() {
        line(y = 100f)
        line(y = 500f)
        assertEquals(2, document.snapshot().penStrokes)
        rub(300f to 50f, 300f to 150f)
        assertEquals(0, document.snapshot().penStrokes)
        line(y = 700f)
        val saved = document.snapshot()
        assertEquals(1, saved.penStrokes)
        val reopened = DrawingDocument().apply { restore(saved) }
        assertTrue(reopened.undo())
        assertEquals(saved.strokes.dropLast(1), reopened.snapshot().strokes)
        assertFalse("a part of a line is no step", reopened.undo())
        assertEquals(3, reopened.strokeCount)
    }

    @Test
    fun blankPaperKeepsThePen() {
        document.selectEraser(true)
        assertFalse(document.isEraser)
        line(y = 100f)
        document.selectEraser(true)
        assertTrue(document.isEraser)
        document.clear()
        assertFalse(document.isEraser)
        assertFalse(document.undo())
    }

    @Test
    fun replayShowsTheErasedDrawing() {
        document.startRecording(now) { now }
        line(y = 100f)
        line(y = 500f)
        rub(300f to 50f, 300f to 150f)
        val rubbed = document.snapshot().strokes
        val rubbedAt = now
        document.undo()
        val restored = document.snapshot().strokes
        now += STEP_MS
        line(y = 700f)
        val replay = requireNotNull(document.finishRecording(now))
        val player = DrawingReplayPlayer(DrawingReplayCodec.decode(DrawingReplayCodec.encode(replay)))
        player.advanceTo(rubbedAt - 1)
        assertSameInk(rubbed, player)
        player.advanceTo(rubbedAt)
        assertSameInk(restored, player)
        player.advanceTo(now)
        assertSameInk(document.snapshot().strokes, player)
    }

    // The time of a shared round ends while the eraser is still on the paper.
    @Test
    fun replayKeepsWhatWasErasedInTime() {
        document.startRecording(now) { now }
        line(y = 100f)
        line(y = 500f)
        document.selectEraser(true)
        document.begin(x = 300f, y = 50f, time = now)
        now += STEP_MS
        document.append(x = 300f, y = 150f, time = now)
        val inTime = document.snapshot().strokes
        val end = now + STEP_MS
        now = end + STEP_MS
        document.append(x = 300f, y = 550f, time = now)
        assertEquals(4, document.strokeCount)
        now += STEP_MS
        document.finish()
        val replay = requireNotNull(document.finishRecording(end))
        assertEquals(end, replay.durationMs)
        val player = DrawingReplayPlayer(DrawingReplayCodec.decode(DrawingReplayCodec.encode(replay)))
        player.advanceTo(end)
        assertSameInk(inTime, player)
    }

    @Test
    fun replayErasesBeforeTheLift() {
        document.startRecording(now) { now }
        line(y = 100f)
        document.selectEraser(true)
        document.begin(x = 300f, y = 100f, time = now)
        val rubbedAt = now
        val rubbed = document.snapshot().strokes
        // The finger rests far beyond the end.
        now += 5_000
        document.finish()
        val replay = requireNotNull(document.finishRecording(rubbedAt + STEP_MS))
        val player = DrawingReplayPlayer(replay)
        player.advanceTo(rubbedAt)
        assertSameInk(rubbed, player)
    }

    // A replay ends right before the eraser lifts, soon after one of the last two marks, or long before.
    @Test
    fun longRubEndsAtAnyMoment() {
        listOf(3, 64, 150, 210, 270, 299).forEach { lastMove ->
            document.reset()
            document.startRecording(now) { now }
            stroke(0f to 100f, 450f to 130f, 900f to 100f)
            document.selectEraser(true)
            document.begin(x = 0f, y = 100f, time = now)
            var inTime = emptyList<Stroke>()
            var end = now
            repeat(300) { move ->
                now += STEP_MS
                document.append(x = 3f * move, y = 100f, time = now)
                if (move == lastMove) {
                    inTime = document.snapshot().strokes
                    end = now
                }
            }
            now += STEP_MS
            document.append(x = 900f, y = 100f, time = now)
            document.finish()
            val player = DrawingReplayPlayer(requireNotNull(document.finishRecording(end)))
            player.advanceTo(end)
            assertSameInk(inTime, player)
        }
    }

    // The longest round. What comes later has no time in the recording.
    @Test
    fun replayEndsWithTheLongestRound() {
        val end = DrawingReplayLimits.MAX_DURATION_MS
        document.startRecording(now) { now }
        line(y = 100f)
        line(y = 500f)
        now = end - STEP_MS
        document.selectEraser(true)
        document.begin(x = 300f, y = 100f, time = now)
        val inTime = document.snapshot().strokes
        now = end + STEP_MS
        document.append(x = 300f, y = 550f, time = now)
        document.finish()
        val replay = requireNotNull(document.finishRecording(end))
        val player = DrawingReplayPlayer(DrawingReplayCodec.decode(DrawingReplayCodec.encode(replay)))
        player.advanceTo(end)
        assertSameInk(inTime, player)
    }

    // The part that was rubbed out too late takes no room from the part that counts.
    @Test
    fun lateRubLeavesRoomInTheReplay() {
        document.startRecording(now) { now }
        document.begin(x = 0f, y = 100f, time = now)
        repeat(LONG_LINE) { document.append(x = it % 900f, y = 100f + it / 900, time = now) }
        document.finish()
        document.selectEraser(true)
        document.begin(x = 0f, y = 100f, time = now)
        val inTime = document.snapshot().strokes
        val end = now
        now += STEP_MS
        document.append(x = 0f, y = 130f, time = now)
        document.finish()
        val replay = requireNotNull(document.finishRecording(end))
        assertFalse(replay.isIncomplete)
        val player = DrawingReplayPlayer(replay)
        player.advanceTo(end)
        assertSameInk(inTime, player)
    }

    private fun assertSameInk(expected: List<Stroke>, player: DrawingReplayPlayer) {
        val shown = player.visibleStrokes.map { stroke -> stroke.points.map { it.x to it.y } }
        assertEquals(expected.size, shown.size)
        expected.zip(shown).forEach { (stroke, points) ->
            assertEquals(stroke.points.size, points.size)
            stroke.points.zip(points).forEach { (point, replayed) ->
                assertEquals(point.x, replayed.first, REPLAY_ACCURACY)
                assertEquals(point.y, replayed.second, REPLAY_ACCURACY)
            }
        }
    }

    private fun line(y: Float) = stroke(100f to y, 300f to y, 500f to y)

    private fun dot(x: Float, y: Float) = stroke(x to y)

    private fun rub(vararg way: Pair<Float, Float>) {
        document.selectEraser(true)
        stroke(*way)
        document.selectEraser(false)
    }

    private fun stroke(vararg way: Pair<Float, Float>) {
        way.forEachIndexed { index, (x, y) ->
            if (index == 0) document.begin(x, y, now) else document.append(x, y, now)
            now += STEP_MS
        }
        document.finish()
        now += STEP_MS
    }

    private companion object {
        const val STEP_MS = 10L
        const val REPLAY_ACCURACY = .1f

        // A replay holds it twice, but not three times.
        const val LONG_LINE = 40_000

        // The eraser moves on in small steps, so the edge it leaves is not perfectly straight.
        const val EDGE_ACCURACY = 2f
    }
}
