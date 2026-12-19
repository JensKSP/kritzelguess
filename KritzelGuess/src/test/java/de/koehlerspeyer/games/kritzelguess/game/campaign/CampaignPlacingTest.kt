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

/** From the preview into the scene: one save for everything, and nothing shown that was not saved. */
class CampaignPlacingTest {
    private fun CampaignHarness.preview(place: CampaignPlace, x: Float = 100f) {
        journey.draw(place.id)
        drawLine(x)
        journey.useMyDrawing()
    }

    private fun CampaignHarness.previewGuessed(place: CampaignPlace) {
        recognizer.guesses = listOf(place.promptId)
        journey.draw(place.id)
        drawLine()
        pass(3_000)
        journey.seeInScene()
    }

    @Test
    fun placedAsFinished() = journeyTest {
        recognizer.guesses = listOf("rabbit")
        openFarm()
        journey.draw(RABBIT.id)
        drawLine()
        journey.seeInScene()
        assertEquals(CampaignScreen.Drawing(RABBIT.id), state.screen)
        pass(3_000)
        journey.keepDrawing()
        drawLine(300f)
        journey.seeInScene()
        val preview = checkNotNull(state.preview)
        assertEquals(RABBIT, preview.place)
        assertEquals(PlacementOutcome.Guessed, preview.drawing.outcome)
        assertEquals(MAX_STARS, preview.drawing.stars)
        assertEquals(2, preview.drawing.strokes.size)
        assertTrue(preview.drawing.strokes.all { stroke -> stroke.points.all { it.timestampMs == 0L } })
        assertTrue(state.progress.placed.isEmpty())
        val writes = store.writes.size
        journey.placeDrawing()
        // The picture, the removed unfinished drawing and the position arrive in one write.
        assertEquals(writes + 1, store.writes.size)
        val saved = checkNotNull(store.saved)
        assertEquals(preview.drawing, saved.placed[RABBIT.id])
        assertTrue(saved.unfinished.isEmpty())
        assertEquals("farm" to RABBIT.id, saved.lastStopId to saved.lastPlaceId)
        assertEquals(saved, state.progress)
        assertEquals(FARM_SCENE, state.screen)
        assertNull(state.preview)
        assertNull(state.attempt)
        assertNull(state.celebration)
        assertTrue(journey.document.isEmpty)
    }

    @Test
    fun unlockFollowsTheSave() =
        journeyTest(FakeStore(filled(RABBIT, PIG))) {
            openFarm()
            journey.draw(COW.id)
            assertEquals(FARM_SCENE, state.screen)
            previewGuessed(CAT)
            store.isSlow = true
            journey.placeDrawing()
            assertEquals(CampaignSave.Saving, state.save)
            assertEquals(CampaignScreen.Preview(CAT.id), state.screen)
            assertEquals(setOf("farm"), state.progress.openedStops)
            assertNull(state.celebration)
            // Impatient taps neither save twice nor leave the preview.
            journey.placeDrawing()
            journey.retrySave()
            journey.drawAgain()
            journey.openMap()
            journey.clearJourney()
            assertTrue(journey.back())
            assertEquals(CampaignScreen.Preview(CAT.id), state.screen)
            val writes = store.writes.size
            store.release()
            assertEquals(writes + 1, store.writes.size)
            assertEquals(CampaignSave.Idle, state.save)
            assertEquals(setOf("farm", "village"), checkNotNull(store.saved).openedStops)
            val village = checkNotNull(CampaignRoute.stop("village"))
            assertEquals(CampaignCelebration(CampaignRoute.farm, CampaignStage.Discover, village), state.celebration)
            journey.closeCelebration()
            assertNull(state.celebration)
            // The village has no scene yet.
            journey.openStop("village")
            assertEquals(FARM_SCENE, state.screen)
            journey.draw(COW.id)
            assertEquals(CampaignScreen.Drawing(COW.id), state.screen)
        }

    @Test
    fun failedSaveCanBeRepeated() =
        journeyTest(FakeStore(filled(RABBIT, PIG))) {
            openFarm()
            preview(CAT)
            val preview = state.preview
            store.isWritable = false
            journey.placeDrawing()
            assertEquals(CampaignSave.Failed, state.save)
            assertEquals(preview, state.preview)
            assertEquals(CampaignScreen.Preview(CAT.id), state.screen)
            assertFalse(CAT.id in state.progress.placed)
            assertNull(state.celebration)
            journey.retrySave()
            assertEquals(CampaignSave.Failed, state.save)
            store.isWritable = true
            // Only the two answers to the failure are open.
            journey.placeDrawing()
            assertEquals(CampaignSave.Failed, state.save)
            journey.retrySave()
            assertEquals(CampaignSave.Idle, state.save)
            assertEquals(preview?.drawing, checkNotNull(store.saved).placed[CAT.id])
            assertNotNull(state.celebration)
        }

    @Test
    fun cancelledSaveKeepsOldPicture() =
        journeyTest(FakeStore(filled(RABBIT))) {
            val old = filled(RABBIT).placed[RABBIT.id]
            openFarm()
            preview(RABBIT, x = 700f)
            store.isWritable = false
            journey.placeDrawing()
            journey.cancelSave()
            assertEquals(CampaignSave.Idle, state.save)
            assertEquals(CampaignScreen.Preview(RABBIT.id), state.screen)
            assertNotNull(state.preview)
            assertEquals(old, state.progress.placed[RABBIT.id])
            assertEquals(old, checkNotNull(store.saved).placed[RABBIT.id])
            // The new drawing is still there for another try.
            assertTrue(journey.back())
            assertEquals(CampaignScreen.Drawing(RABBIT.id), state.screen)
            assertEquals(1, journey.document.strokeCount)
            store.isWritable = true
            journey.useMyDrawing()
            journey.placeDrawing()
            assertEquals(700f, checkNotNull(store.saved).placed.getValue(RABBIT.id).strokes[0].points[0].x)
        }

    @Test
    fun redrawDoesNotCelebrate() =
        journeyTest(FakeStore(filled(RABBIT, PIG, CAT))) {
            val old = filled(CAT).placed[CAT.id]
            openFarm()
            preview(CAT, x = 700f)
            assertEquals(old, state.progress.placed[CAT.id])
            journey.drawAgain()
            assertEquals(CampaignScreen.Drawing(CAT.id), state.screen)
            assertTrue(journey.document.isEmpty)
            assertFalse(attempt.isGuessed)
            assertNull(state.preview)
            assertTrue(state.progress.unfinished.isEmpty())
            assertEquals(old, state.progress.placed[CAT.id])
            drawLine(800f)
            journey.useMyDrawing()
            journey.placeDrawing()
            assertEquals(800f, state.progress.placed.getValue(CAT.id).strokes[0].points[0].x)
            assertEquals(3, state.progress.placed.size)
            assertNull(state.celebration)
        }

    @Test
    fun drawAgainForgetsTheSuccess() = journeyTest {
        recognizer.guesses = listOf("rabbit")
        openFarm()
        journey.draw(RABBIT.id)
        drawLine()
        pass(3_000)
        journey.seeInScene()
        journey.drawAgain()
        assertFalse(attempt.isGuessed)
        drawLine()
        pass(2_950)
        assertFalse(attempt.isGuessed)
        pass(50)
        assertTrue(attempt.isGuessed)
    }

    @Test
    fun saveFinishesAfterLeaving() =
        journeyTest(FakeStore(filled(RABBIT, PIG))) {
            openFarm()
            preview(CAT)
            store.isSlow = true
            journey.placeDrawing()
            journey.leave()
            assertEquals(CampaignScreen.Map, state.screen)
            store.release()
            assertEquals(setOf(RABBIT.id, PIG.id, CAT.id), checkNotNull(store.saved).placed.keys)
            assertTrue(checkNotNull(store.saved).unfinished.isEmpty())
            assertEquals(CampaignSave.Idle, state.save)
            assertNull(state.celebration)
            journey.open()
            assertEquals(CampaignScreen.Map, state.screen)
            assertEquals(1, state.progress.stampDetails(CampaignRoute.farm))
        }

    @Test
    fun failureAfterLeavingKeepsInk() = journeyTest {
        openFarm()
        preview(RABBIT)
        store.isSlow = true
        store.isWritable = false
        journey.placeDrawing()
        journey.leave()
        store.isSlow = false
        store.release()
        assertEquals(CampaignSave.Idle, state.save)
        assertTrue(state.progress.placed.isEmpty())
        assertTrue(RABBIT.id in state.progress.unfinished)
    }

    @Test
    fun backgroundWritesNothingOlder() = journeyTest {
        openFarm()
        preview(RABBIT)
        store.isSlow = true
        journey.placeDrawing()
        journey.setResumed(false)
        store.isSlow = false
        store.release()
        assertEquals(setOf(RABBIT.id), checkNotNull(store.saved).placed.keys)
        assertTrue(checkNotNull(store.saved).unfinished.isEmpty())
    }
}
