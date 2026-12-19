/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.game.campaign

import de.koehlerspeyer.games.kritzelguess.ml.EngineStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Leaving and coming back, also after the process was killed, and starting over. */
class CampaignReturnTest {
    private val draft = UnfinishedDrawing("pig", listOf(line(1f), line(2f), line(3f)), guessedStrokes = 2)
    private val visited = filled(RABBIT).withUnfinished(PIG, draft)

    @Test
    fun backKeepsOneDrawingPerPlace() = journeyTest {
        openFarm()
        journey.draw(RABBIT.id)
        drawLine(100f)
        assertTrue(journey.back())
        assertEquals(FARM_SCENE, state.screen)
        assertNull(state.attempt)
        journey.draw(PIG.id)
        assertTrue(journey.document.isEmpty)
        drawLine(200f)
        drawLine(300f)
        journey.back()
        val unfinished = checkNotNull(store.saved).unfinished
        assertEquals(listOf(1, 2), listOf(RABBIT, PIG).map { unfinished.getValue(it.id).strokes.size })
        journey.draw(RABBIT.id)
        assertEquals(1, journey.document.strokeCount)
        // Emptied paper removes the drawing.
        journey.clear()
        journey.back()
        assertEquals(setOf(PIG.id), checkNotNull(store.saved).unfinished.keys)
        assertTrue(journey.back())
        assertEquals(CampaignScreen.Map, state.screen)
        assertFalse(journey.back())
        journey.openPassport()
        assertEquals(CampaignScreen.Passport, state.screen)
        assertTrue(journey.back())
        assertEquals(CampaignScreen.Map, state.screen)
    }

    @Test
    fun reopenedSuccessStaysASuccess() = journeyTest {
        recognizer.guesses = listOf("rabbit")
        openFarm()
        journey.draw(RABBIT.id)
        drawLine()
        pass(3_000)
        drawLine(300f)
        journey.back()
        recognizer.guesses = listOf("dog")
        journey.draw(RABBIT.id)
        pass(60_000)
        assertEquals(1, attempt.guessedStrokes)
        assertTrue(attempt.round.guessHistory.isEmpty())
        journey.undo()
        journey.undo()
        assertEquals(1, journey.document.strokeCount)
    }

    @Test
    fun openingTwiceChangesNothing() = journeyTest {
        openFarm()
        journey.draw(RABBIT.id)
        drawLine()
        val before = state
        journey.open()
        journey.open(CampaignScreen.Passport)
        assertEquals(before, state)
        journey.leave()
        assertEquals(CampaignScreen.Map, state.screen)
        assertEquals(1, checkNotNull(store.saved).unfinished.size)
        journey.open()
        assertEquals(CampaignScreen.Map, state.screen)
    }

    @Test
    fun openingWakesOnlyAStoppedEngine() = journeyTest {
        recognizer.status.value = EngineStatus.Stopped
        journey.open()
        assertEquals(1, engineRequests)
        assertEquals(CampaignEngine.Loading, state.engine)
        journey.leave()
        recognizer.status.value = engineReady()
        journey.open()
        assertEquals(1, engineRequests)
    }

    private fun restored(screen: CampaignScreen?, expected: CampaignScreen, saved: CampaignProgress = visited) =
        journeyTest(FakeStore(saved)) {
            recognizer.status.value = EngineStatus.Loading
            journey.setResumed(true)
            journey.open(screen)
            assertTrue(state.isLoaded)
            assertEquals(expected, state.screen)
            assertEquals(expected is CampaignScreen.Drawing, state.attempt != null)
        }

    @Test
    fun everyScreenReturns() {
        restored(null, CampaignScreen.Map)
        restored(CampaignScreen.Map, CampaignScreen.Map)
        restored(CampaignScreen.Passport, CampaignScreen.Passport)
        restored(FARM_SCENE, FARM_SCENE)
        restored(CampaignScreen.Drawing(PIG.id), CampaignScreen.Drawing(PIG.id))
        restored(CampaignScreen.Drawing(RABBIT.id), CampaignScreen.Drawing(RABBIT.id))
        restored(CampaignScreen.Preview(PIG.id), CampaignScreen.Drawing(PIG.id))
    }

    @Test
    fun impossibleScreensFallBack() {
        // The previewed rabbit was placed before the process ended.
        restored(CampaignScreen.Preview(RABBIT.id), FARM_SCENE)
        restored(CampaignScreen.Scene("village"), CampaignScreen.Map)
        restored(CampaignScreen.Scene("atlantis"), CampaignScreen.Map)
        restored(CampaignScreen.Drawing(COW.id), CampaignScreen.Map)
        restored(CampaignScreen.Drawing("atlantis_gate"), CampaignScreen.Map)
    }

    @Test
    fun restoredDrawingKeepsSuccess() =
        journeyTest(FakeStore(visited)) {
            recognizer.status.value = EngineStatus.Loading
            journey.setResumed(true)
            journey.open(CampaignScreen.Drawing(PIG.id))
            assertEquals(draft.strokes, journey.document.snapshot().strokes)
            assertEquals(2, attempt.guessedStrokes)
            assertTrue(attempt.isPaperOpen)
            repeat(3) { journey.undo() }
            assertEquals(2, journey.document.strokeCount)
        }

    @Test
    fun restoredDrawingWaitsForEngine() =
        journeyTest(FakeStore(filled(RABBIT).withUnfinished(PIG, draft.copy(guessedStrokes = null)))) {
            recognizer.status.value = EngineStatus.Loading
            journey.setResumed(true)
            journey.open(CampaignScreen.Drawing(PIG.id))
            assertFalse(attempt.isPaperOpen)
            pass(60_000)
            assertFalse(attempt.isStuck)
            recognizer.guesses = listOf("pig")
            recognizer.status.value = engineReady()
            assertTrue(attempt.isPaperOpen)
            pass(2_950)
            assertFalse(attempt.isGuessed)
            pass(50)
            assertEquals(3, attempt.guessedStrokes)
        }

    @Test
    fun guessedDraftNeedsNoRobot() =
        journeyTest(FakeStore(visited)) {
            recognizer.status.value = EngineStatus.Failed(IllegalStateException("lost"))
            openFarm()
            journey.draw(CAT.id)
            assertEquals(FARM_SCENE, state.screen)
            journey.draw(PIG.id)
            assertTrue(attempt.isPaperOpen)
            journey.seeInScene()
            journey.placeDrawing()
            assertEquals(PlacementOutcome.Guessed, checkNotNull(store.saved).placed.getValue(PIG.id).outcome)
        }

    @Test
    fun unreadableDiskIsUntouched() =
        journeyTest(FakeStore(visited)) {
            store.isReadable = false
            openFarm()
            assertFalse(state.isLoaded)
            assertTrue(state.isUnreadable)
            assertEquals(CampaignScreen.Map, state.screen)
            journey.draw(RABBIT.id)
            journey.openPassport()
            journey.clearJourney()
            journey.setResumed(false)
            assertFalse(journey.back())
            assertTrue(store.writes.isEmpty())
            assertEquals(visited, store.saved)
            // The disk recovers while the player waits.
            store.isReadable = true
            pass(2_000)
            assertTrue(state.isLoaded)
            assertFalse(state.isUnreadable)
            assertEquals(visited, state.progress)
        }

    @Test
    fun leavingStopsTheReading() =
        journeyTest(FakeStore(visited)) {
            store.isReadable = false
            journey.open()
            journey.leave()
            idle()
            store.isReadable = true
            journey.open(FARM_SCENE)
            assertEquals(FARM_SCENE, state.screen)
            assertEquals(visited, state.progress)
        }

    @Test
    fun failedDraftIsWrittenLater() = journeyTest {
        openFarm()
        store.isWritable = false
        journey.draw(RABBIT.id)
        drawLine()
        journey.back()
        assertEquals(CampaignSave.Idle, state.save)
        assertEquals(setOf(RABBIT.id), state.progress.unfinished.keys)
        store.isWritable = true
        journey.setResumed(false)
        assertEquals(setOf(RABBIT.id), checkNotNull(store.saved).unfinished.keys)
    }

    @Test
    fun backgroundSaveFinishes() = journeyTest {
        openFarm()
        journey.draw(RABBIT.id)
        drawLine()
        store.isSlow = true
        journey.setResumed(false)
        journey.leave()
        close()
        store.isSlow = false
        store.release()
        assertEquals(setOf(RABBIT.id), checkNotNull(store.saved).unfinished.keys)
    }

    @Test
    fun clearingStartsOver() =
        journeyTest(FakeStore(visited)) {
            openFarm()
            store.isClearable = false
            journey.clearJourney()
            assertEquals(CampaignSave.Failed, state.save)
            assertEquals(visited.placed, state.progress.placed)
            store.isClearable = true
            journey.retrySave()
            assertEquals(CampaignSave.Idle, state.save)
            assertEquals(CampaignScreen.Map, state.screen)
            assertEquals(CampaignProgress(), state.progress)
            assertNull(store.saved)
            // Nothing left over writes the old journey again.
            journey.setResumed(false)
            assertNull(store.saved)
        }

    @Test
    fun oldFilesCanBeDeleted() {
        val store = FakeStore().apply { hasOldFiles = true }
        journeyTest(store) {
            journey.open()
            assertTrue(state.isClearable)
            journey.clearJourney()
            assertFalse(state.isClearable)
        }
    }
}
