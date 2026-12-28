/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.game.campaign

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** From the paper into the scene: one save for everything, and nothing shown that was not saved. */
class CampaignPlacingTest {
    private fun CampaignHarness.sketch(place: CampaignPlace, x: Float = 100f) {
        journey.draw(place.id)
        drawLine(x)
    }

    private fun CampaignHarness.guess(place: CampaignPlace) {
        recognizer.guesses = listOf(place.promptId)
        sketch(place)
        pass(3_000)
    }

    private fun CampaignHarness.savedX(place: CampaignPlace) =
        checkNotNull(store.saved).placed.getValue(place.id).strokes[0].points[0].x

    @Test
    fun placedAsFinished() = journeyTest {
        recognizer.guesses = listOf("pumpkin")
        openFarm()
        journey.draw(PUMPKIN.id)
        drawLine()
        journey.placeDrawing()
        assertEquals(CampaignScreen.Drawing(PUMPKIN.id), state.screen)
        pass(3_000)
        journey.keepDrawing()
        drawLine(300f)
        val writes = store.writes.size
        journey.placeDrawing()
        // The picture, the removed unfinished drawing and the position arrive in one write.
        assertEquals(writes + 1, store.writes.size)
        val saved = checkNotNull(store.saved)
        val placed = saved.placed.getValue(PUMPKIN.id)
        assertEquals(PlacementOutcome.Guessed, placed.outcome)
        assertEquals(2, placed.stars)
        assertEquals(2, placed.strokes.size)
        assertTrue(placed.strokes.all { stroke -> stroke.points.all { it.timestampMs == 0L } })
        assertTrue(saved.unfinished.isEmpty())
        assertEquals("farm" to PUMPKIN.id, saved.lastStopId to saved.lastPlaceId)
        assertEquals(saved, state.progress)
        assertEquals(FARM_SCENE, state.screen)
        assertEquals(PUMPKIN.id, state.landedPlaceId)
        assertNull(state.attempt)
        assertNull(state.celebration)
        assertTrue(journey.document.isEmpty)
        // It has landed once the player goes on.
        journey.draw(PIG.id)
        assertNull(state.landedPlaceId)
        journey.back()
        assertNull(state.landedPlaceId)
    }

    @Test
    fun unlockFollowsTheSave() =
        journeyTest(FakeStore(ALMOST_DONE)) {
            openFarm()
            guess(WHEELBARROW)
            store.isSlow = true
            journey.placeDrawing()
            assertEquals(CampaignSave.Saving, state.save)
            assertEquals(CampaignScreen.Drawing(WHEELBARROW.id), state.screen)
            assertFalse(attempt.isPaperOpen)
            assertEquals(setOf("farm"), state.progress.openedStops)
            assertNull(state.celebration)
            // Impatient taps neither save twice nor leave the paper.
            journey.placeDrawing()
            journey.useMyDrawing()
            journey.retrySave()
            journey.openMap()
            assertTrue(journey.back())
            assertEquals(CampaignScreen.Drawing(WHEELBARROW.id), state.screen)
            val writes = store.writes.size
            store.release()
            assertEquals(writes + 1, store.writes.size)
            assertEquals(CampaignSave.Idle, state.save)
            assertEquals(setOf("farm", "village"), checkNotNull(store.saved).openedStops)
            val village = checkNotNull(CampaignRoute.stop("village"))
            assertEquals(CampaignCelebration(CampaignRoute.farm, opened = village), state.celebration)
            assertEquals(WHEELBARROW.id, state.landedPlaceId)
            journey.closeCelebration()
            assertNull(state.celebration)
            // The road leads no further than the next stop.
            journey.openStop("clothes")
            assertEquals(FARM_SCENE, state.screen)
            journey.openStop("village")
            assertEquals(CampaignScreen.Scene("village"), state.screen)
        }

    @Test
    fun failedSaveCanBeRepeated() =
        journeyTest(FakeStore(ALMOST_DONE)) {
            openFarm()
            sketch(WHEELBARROW, x = 700f)
            store.isWritable = false
            journey.useMyDrawing()
            assertEquals(CampaignSave.Failed, state.save)
            assertEquals(CampaignScreen.Drawing(WHEELBARROW.id), state.screen)
            assertFalse(attempt.isPaperOpen)
            assertFalse(WHEELBARROW.id in state.progress.placed)
            assertNull(state.celebration)
            journey.retrySave()
            assertEquals(CampaignSave.Failed, state.save)
            store.isWritable = true
            // Only the two answers to the failure are open.
            journey.useMyDrawing()
            assertEquals(CampaignSave.Failed, state.save)
            journey.retrySave()
            assertEquals(CampaignSave.Idle, state.save)
            assertEquals(700f, savedX(WHEELBARROW))
            assertNotNull(state.celebration)
        }

    @Test
    fun cancelledSaveKeepsOldPicture() =
        journeyTest(FakeStore(filled(PUMPKIN))) {
            val old = filled(PUMPKIN).placed[PUMPKIN.id]
            openFarm()
            sketch(PUMPKIN, x = 700f)
            store.isWritable = false
            journey.useMyDrawing()
            journey.cancelSave()
            assertEquals(CampaignSave.Idle, state.save)
            assertEquals(old, state.progress.placed[PUMPKIN.id])
            assertEquals(old, checkNotNull(store.saved).placed[PUMPKIN.id])
            // The new drawing is still on its open paper for another try.
            assertEquals(CampaignScreen.Drawing(PUMPKIN.id), state.screen)
            assertTrue(attempt.isPaperOpen)
            assertEquals(1, journey.document.strokeCount)
            store.isWritable = true
            journey.useMyDrawing()
            assertEquals(700f, savedX(PUMPKIN))
        }

    @Test
    fun redrawDoesNotCelebrate() =
        journeyTest(FakeStore(ALMOST_DONE.withPlaced(WHEELBARROW, placed(WHEELBARROW)))) {
            val old = filled(WHEELBARROW).placed[WHEELBARROW.id]
            openFarm()
            journey.draw(WHEELBARROW.id)
            assertTrue(journey.document.isEmpty)
            assertFalse(attempt.isGuessed)
            drawLine(700f)
            // Until the player puts the new drawing into the picture, the old one stays.
            journey.back()
            assertEquals(old, state.progress.placed[WHEELBARROW.id])
            journey.draw(WHEELBARROW.id)
            journey.useMyDrawing()
            assertEquals(700f, savedX(WHEELBARROW))
            assertTrue(state.progress.isComplete(CampaignRoute.farm))
            assertEquals(WHEELBARROW.id, state.landedPlaceId)
            assertNull(state.celebration)
        }

    @Test
    fun saveFinishesAfterLeaving() =
        journeyTest(FakeStore(ALMOST_DONE)) {
            openFarm()
            sketch(WHEELBARROW)
            store.isSlow = true
            journey.useMyDrawing()
            journey.leave()
            assertEquals(CampaignScreen.Map, state.screen)
            store.isSlow = false
            store.release()
            assertTrue(checkNotNull(store.saved).isComplete(CampaignRoute.farm))
            assertTrue(checkNotNull(store.saved).unfinished.isEmpty())
            assertEquals(CampaignSave.Idle, state.save)
            assertNull(state.celebration)
            assertNull(state.landedPlaceId)
            journey.open()
            assertEquals(CampaignScreen.Map, state.screen)
            assertTrue(state.progress.isComplete(CampaignRoute.farm))
        }

    @Test
    fun failureAfterLeavingKeepsInk() = journeyTest {
        openFarm()
        sketch(PUMPKIN)
        store.isSlow = true
        store.isWritable = false
        journey.useMyDrawing()
        journey.leave()
        store.isSlow = false
        store.release()
        assertEquals(CampaignSave.Idle, state.save)
        assertTrue(state.progress.placed.isEmpty())
        assertTrue(PUMPKIN.id in state.progress.unfinished)
    }

    @Test
    fun backgroundWritesNothingOlder() = journeyTest {
        openFarm()
        sketch(PUMPKIN)
        store.isSlow = true
        journey.useMyDrawing()
        journey.setResumed(false)
        store.isSlow = false
        store.release()
        assertEquals(setOf(PUMPKIN.id), checkNotNull(store.saved).placed.keys)
        assertTrue(checkNotNull(store.saved).unfinished.isEmpty())
    }
}
