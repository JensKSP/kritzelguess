/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.game.campaign

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class CampaignJournalTest {
    private val draft = UnfinishedDrawing("pig", listOf(line()))

    @Test
    fun laterWritesSeeEarlierOnes() = runTest {
        val store = FakeStore()
        val journal = CampaignJournal(store)
        assertTrue(journal.load())
        store.isSlow = true
        journal.update { it.withUnfinished(PIG, draft) }
        val first = async { journal.save() }
        runCurrent()
        // Both wait for the first write. Neither may bring back what it knew when it was asked for.
        val placing = async { journal.commit { it.withPlaced(PIG, placed(PIG)) } }
        val last = async { journal.save() }
        runCurrent()
        assertTrue(store.writes.isEmpty())
        store.release()
        runCurrent()
        assertEquals(listOf(setOf(PIG.id)), store.writes.map { it.unfinished.keys })
        assertTrue(journal.progress.placed.isEmpty())
        // This change arrives while the placement is being written.
        journal.update { it.withUnfinished(OWL, draft.copy(promptId = "owl")) }
        store.release()
        runCurrent()
        store.release()
        assertTrue(first.await() && placing.await() && last.await())
        assertEquals(3, store.writes.size)
        assertEquals(journal.progress, store.saved)
        assertEquals(setOf(PIG.id), journal.progress.placed.keys)
        assertEquals(setOf(OWL.id), journal.progress.unfinished.keys)
    }

    @Test
    fun failedCommitChangesNothing() = runTest {
        val store = FakeStore(filled(PUMPKIN))
        val journal = CampaignJournal(store)
        journal.load()
        store.isWritable = false
        assertFalse(journal.commit { it.withPlaced(PIG, placed(PIG)) })
        assertEquals(filled(PUMPKIN), journal.progress)
        store.isWritable = true
        assertTrue(journal.save())
        assertTrue(store.writes.isEmpty())
    }

    @Test
    fun windowsKeepEachOthersPictures() = runTest {
        val store = FakeStore()
        val (left, right) = List(2) { CampaignJournal(store).apply { load() } }
        assertTrue(left.commit { it.withPlaced(PUMPKIN, placed(PUMPKIN)) })
        right.update { it.withUnfinished(OWL, draft.copy(promptId = "owl")) }
        assertTrue(right.commit { it.withPlaced(PIG, placed(PIG)) })
        assertEquals(setOf(PUMPKIN.id, PIG.id), checkNotNull(store.saved).placed.keys)
        assertEquals(store.saved, right.progress)
        // The other window learns about both with its next write, even if it has nothing new itself.
        assertTrue(left.save())
        assertEquals(store.saved, left.progress)
    }

    @Test
    fun nothingIsWrittenBeforeReading() = runTest {
        val store = FakeStore(filled(PUMPKIN))
        store.isReadable = false
        val journal = CampaignJournal(store)
        assertFalse(journal.load())
        assertFalse(journal.save())
        assertFalse(journal.commit { it.withPlaced(PIG, placed(PIG)) })
        assertEquals(filled(PUMPKIN), store.saved)
    }

    @Test
    fun unknownPlacesSurvive() = runTest {
        val foreign = mapOf("harbor_pier" to placed(PIG).copy(promptId = "anchor"))
        val saved = ALMOST_DONE.run { copy(placed = placed + foreign, openedStops = setOf("harbor")) }
        val store = FakeStore(saved.copy(routeRevision = CampaignRoute.REVISION + 1))
        val journal = CampaignJournal(store)
        journal.load()
        journal.commit { it.withPlaced(WHEELBARROW, placed(WHEELBARROW)) }
        val written = checkNotNull(store.saved)
        assertEquals(foreign["harbor_pier"], written.placed["harbor_pier"])
        assertEquals(setOf("farm", "village", "harbor"), written.openedStops)
        assertEquals(CampaignRoute.REVISION + 1, written.routeRevision)
    }
}
