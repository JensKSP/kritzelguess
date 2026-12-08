/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.drawing

import java.io.IOException
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class DrawingReplayTest {
    @Test
    fun editHistoryReplaysAtEditTime() {
        var now = 1000L
        val document = DrawingDocument()
        document.startRecording(now) { now }
        document.begin(x = 10f, y = 20f, time = now)
        now += 10
        document.append(x = 30f, y = 40f, time = now)
        now += 10
        document.finish()
        now += 10
        document.undo()
        now += 10
        document.begin(x = 60f, y = 70f, time = now)
        now += 10
        document.finish()
        now += 10
        document.clear()
        now += 10
        document.begin(x = 90f, y = 100f, time = now)
        now += 10
        document.finish()
        val replay = requireNotNull(document.finishRecording(now))
        val player = DrawingReplayPlayer(DrawingReplayCodec.decode(DrawingReplayCodec.encode(replay)))
        player.advanceTo(15)
        assertEquals(2, player.visibleStrokes.single().points.size)
        val firstStroke = player.visibleStrokes.single()
        assertEquals(10f, firstStroke.points.first().x)
        player.advanceTo(35)
        assertTrue(player.visibleStrokes.isEmpty())
        player.advanceTo(55)
        val secondStroke = player.visibleStrokes.single()
        assertEquals(60f, secondStroke.points.single().x)
        player.advanceTo(65)
        assertTrue(player.visibleStrokes.isEmpty())
        player.advanceTo(80)
        val thirdStroke = player.visibleStrokes.single()
        assertEquals(90f, thirdStroke.points.single().x)
        player.advanceTo(15)
        assertEquals(2, player.visibleStrokes.single().points.size)
    }

    @Test
    fun activeClockOmitsPausedTime() {
        var physicalTime = 1000L
        var pausedAt: Long? = null
        var totalPause = 0L
        val activeClock = { (pausedAt ?: physicalTime) - totalPause }
        val document = DrawingDocument()
        document.startRecording(activeClock(), activeClock)
        physicalTime += 500
        document.begin(x = 10f, y = 20f, time = physicalTime)
        pausedAt = physicalTime
        physicalTime += 20_000
        assertEquals(500L, document.recordedReplay()?.durationMs)
        totalPause += physicalTime - pausedAt
        pausedAt = null
        physicalTime += 500
        document.append(x = 30f, y = 40f, time = physicalTime)
        pausedAt = physicalTime
        physicalTime += 20_000
        assertEquals(1000L, document.recordedReplay()?.durationMs)
        totalPause += physicalTime - pausedAt
        pausedAt = null
        physicalTime += 500
        document.append(x = 50f, y = 60f, time = physicalTime)
        document.finish()
        val replay = requireNotNull(document.finishRecording(activeClock()))
        assertEquals(1500L, replay.durationMs)
        val pointTimes = replay.events.filter { it.type == DrawingReplayEventType.POINT }.map { it.timeMs }
        assertEquals(listOf(1000L, 1500L), pointTimes)
        val actualPoints = document.snapshot().strokes.single().points
        assertEquals(3, actualPoints.size)
        assertEquals(50f, actualPoints.last().x)
        assertEquals(replay, DrawingReplayCodec.decode(DrawingReplayCodec.encode(replay)))
    }

    @Test
    fun finalReplayStaysFrozen() {
        var now = 1000L
        val document = DrawingDocument()
        document.startRecording(now) { now }
        document.begin(x = 10f, y = 20f, time = now)
        now = 1040
        document.append(x = 30f, y = 40f, time = now)
        now = 1100
        document.finish()
        val beforeFreeze = document.version.value
        val inferenceRevision = document.revision
        val replay = requireNotNull(document.finishRecording(1050))
        assertTrue(document.version.value > beforeFreeze)
        assertEquals(inferenceRevision, document.revision)
        assertEquals(50L, replay.durationMs)
        assertEquals(DrawingReplayEventType.LOCK, replay.events.last().type)
        assertFalse(replay.events.any { it.timeMs > 50 })
        now = 5000
        val frozenVersion = document.version.value
        assertSame(replay, document.recordedReplay())
        assertSame(replay, document.finishRecording(now))
        assertEquals(frozenVersion, document.version.value)
        DrawingReplayCodec.decode(DrawingReplayCodec.encode(replay))
    }

    @Test
    fun activePrefixesAndChunks() {
        var now = 500L
        val document = DrawingDocument()
        document.setViewportBounds(DrawingBounds(left = -512f, top = 0f, right = 1536f, bottom = 1024f))
        document.startRecording(now) { now }
        document.begin(x = -200f, y = 20f, time = now)
        repeat(1500) { index ->
            now++
            document.append(x = index.toFloat(), y = 300f, time = now)
        }
        val replay = requireNotNull(document.recordedReplay())
        val encoded = DrawingReplayCodec.encode(replay)
        assertEquals(replay, DrawingReplayCodec.decode(encoded))
        val chunks = DrawingReplayCodec.chunks(encoded)
        assertTrue(chunks.size > 1)
        assertTrue(chunks.all { it.size <= DrawingReplayLimits.CHUNK_BYTES })
        val joined = chunks.fold(ByteArray(0)) { all, chunk -> all + chunk }
        assertArrayEquals(encoded, joined)
        assertEquals(-512f, replay.bounds.left)
        document.reset()
        assertEquals(null, document.recordedReplay())
    }

    @Test
    fun recordingCapKeepsDrawing() {
        var now = 0L
        val document = DrawingDocument()
        document.startRecording(now) { now }
        document.begin(x = 0f, y = 0f, time = now)
        repeat(DrawingReplayLimits.MAX_POINTS) { index ->
            now = index.toLong()
            document.append(x = index + 1f, y = 0f, time = now)
        }
        val replay = requireNotNull(document.finishRecording(now))
        assertTrue(replay.isIncomplete)
        assertTrue(replay.events.size <= DrawingReplayLimits.MAX_EVENTS)
        val actualPoints = document.snapshot().strokes.single().points
        assertTrue(actualPoints.size > DrawingReplayLimits.MAX_POINTS)
        assertTrue(DrawingReplayCodec.encode(replay).size <= DrawingReplayLimits.MAX_BYTES)
    }

    @Test
    fun rejectMalformedReplay() {
        val valid =
            DrawingReplayCodec.encode(
                DrawingReplay(bounds = DrawingBounds(), brushWidth = 24f, durationMs = 1, events = emptyList()),
            )
        reject(valid.copyOf(4))
        reject(valid + byteArrayOf(1))
        reject(valid.copyOf().also { it[29] = 127 })
        reject(
            valid.copyOf().also { bytes ->
                bytes[9] = 127
                bytes[10] = -128
                bytes[11] = 0
                bytes[12] = 0
            },
        )
        val one =
            DrawingReplayCodec.encode(
                DrawingReplay(
                    bounds = DrawingBounds(),
                    brushWidth = 24f,
                    durationMs = 1,
                    events =
                        listOf(
                            DrawingReplayEvent(
                                type = DrawingReplayEventType.BEGIN,
                                timeMs = 0,
                                strokeId = 1,
                                x = 0f,
                                y = 0f,
                            ),
                        ),
                ),
            )
        reject(one.copyOf(one.size - 1))
        reject(one.copyOf().also { it[33] = 127 })
        reject(
            one.copyOfRange(fromIndex = 0, toIndex = 34) +
                byteArrayOf(-128, -128, -128, -128, -128, 0) +
                one.copyOfRange(fromIndex = 35, toIndex = one.size),
        )
    }

    @Test
    fun rejectInvalidEditHistory() {
        val begin = DrawingReplayEvent(type = DrawingReplayEventType.BEGIN, timeMs = 0, strokeId = 1, x = 10f, y = 10f)
        val end = DrawingReplayEvent(type = DrawingReplayEventType.END, timeMs = 1, strokeId = 1)
        val clear = DrawingReplayEvent(type = DrawingReplayEventType.CLEAR, timeMs = 2)
        val undo = DrawingReplayEvent(type = DrawingReplayEventType.UNDO, timeMs = 3, strokeId = 1)
        rejectReplay(listOf(begin, end, clear, undo))
        rejectReplay(
            listOf(begin, DrawingReplayEvent(type = DrawingReplayEventType.LOCK, timeMs = 1), end.copy(timeMs = 2)),
        )
        rejectReplay(listOf(begin.copy(x = Float.NaN)))
        rejectReplay(listOf(begin, end.copy(timeMs = 0), begin.copy(timeMs = 1)))
    }

    private fun rejectReplay(events: List<DrawingReplayEvent>) {
        var isRejected = false
        try {
            DrawingReplayCodec.encode(
                DrawingReplay(bounds = DrawingBounds(), brushWidth = 24f, durationMs = 10, events = events),
            )
        } catch (_: IllegalArgumentException) {
            isRejected = true
        }
        assertTrue("Invalid replay was accepted", isRejected)
    }

    private fun reject(bytes: ByteArray) {
        var isRejected = false
        try {
            DrawingReplayCodec.decode(bytes)
        } catch (_: IllegalArgumentException) {
            isRejected = true
        } catch (_: IOException) {
            isRejected = true
        }
        assertTrue("Malformed replay was accepted", isRejected)
    }
}
