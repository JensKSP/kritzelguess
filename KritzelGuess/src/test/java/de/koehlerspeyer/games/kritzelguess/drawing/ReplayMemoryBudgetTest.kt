/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.drawing

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ReplayMemoryBudgetTest {
    @Test
    fun fourLargeLogsStayBounded() {
        val replay = largeReplay()
        var resident = emptyMap<String, DrawingReplay>()
        listOf("a", "b", "c", "d").forEach { id ->
            resident = ReplayMemoryBudget.retain(resident, id, replay)
            assertTrue(resident.values.sumOf(ReplayMemoryBudget::estimate) <= ReplayMemoryBudget.MAX_RESIDENT_BYTES)
        }
        assertEquals(setOf("c", "d"), resident.keys)
    }

    @Test
    fun replacementReleasesItsBudget() {
        val large = largeReplay()
        val small = large.copy(events = emptyList())
        val retained = ReplayMemoryBudget.retain(mapOf("a" to large, "b" to large), "a", small)
        assertEquals(setOf("a", "b"), retained.keys)
        assertEquals(small, retained.getValue("a"))
        assertTrue(retained.values.sumOf(ReplayMemoryBudget::estimate) <= ReplayMemoryBudget.MAX_RESIDENT_BYTES)
    }

    @Test
    fun oversizedLogCannotEnterCache() {
        val event = DrawingReplayEvent(type = DrawingReplayEventType.POINT, timeMs = 0)
        val huge =
            DrawingReplay(bounds = DrawingBounds(), brushWidth = 24f, durationMs = 0, events = List(300_000) { event })
        assertTrue(ReplayMemoryBudget.retain(emptyMap(), "a", huge).isEmpty())
    }

    private fun largeReplay(): DrawingReplay {
        val events = buildList {
            add(DrawingReplayEvent(type = DrawingReplayEventType.BEGIN, timeMs = 0, strokeId = 1))
            repeat(99_997) { index ->
                add(DrawingReplayEvent(type = DrawingReplayEventType.POINT, timeMs = index + 1L, strokeId = 1))
            }
            add(DrawingReplayEvent(type = DrawingReplayEventType.END, timeMs = 100_000, strokeId = 1))
            add(DrawingReplayEvent(type = DrawingReplayEventType.LOCK, timeMs = 100_001))
        }
        return DrawingReplay(bounds = DrawingBounds(), brushWidth = 24f, durationMs = 100_001, events = events)
    }
}
