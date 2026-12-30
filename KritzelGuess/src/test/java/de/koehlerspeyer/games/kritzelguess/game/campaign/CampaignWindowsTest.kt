/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.game.campaign

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** A second window of the app writes to the same journey. Here the store changes behind this window's back. */
class CampaignWindowsTest {
    private val otherDraft = UnfinishedDrawing("pumpkin", listOf(line(), line(300f)))

    private fun CampaignHarness.sketch(place: CampaignPlace) {
        journey.draw(place.id)
        drawLine()
    }

    @Test
    fun untouchedPaperChangesNothing() = journeyTest {
        openFarm()
        journey.draw(PUMPKIN.id)
        val other = CampaignProgress().withUnfinished(PUMPKIN, otherDraft)
        store.saved = other
        journey.back()
        assertEquals(other.unfinished, checkNotNull(store.saved).unfinished)
        assertEquals(other.unfinished, state.progress.unfinished)
        // The same goes for a drawing that came back and was only looked at.
        journey.draw(PUMPKIN.id)
        val better = otherDraft.copy(strokes = listOf(line(500f)))
        store.saved = CampaignProgress().withUnfinished(PUMPKIN, better)
        journey.setResumed(false)
        journey.back()
        assertEquals(mapOf(PUMPKIN.id to better), state.progress.unfinished)
    }

    @Test
    fun guessBelongsToItsLines() =
        journeyTest(FakeStore(CampaignProgress().withUnfinished(PUMPKIN, otherDraft))) {
            recognizer.guesses = listOf("pumpkin")
            openFarm()
            journey.draw(PUMPKIN.id)
            pass(3_000)
            journey.setResumed(false)
            val guessed = otherDraft.copy(guessedStrokes = 2, level = PUMPKIN.level)
            assertEquals(mapOf(PUMPKIN.id to guessed), checkNotNull(store.saved).unfinished)
            journey.setResumed(true)
            journey.back()
            // This time the other window draws on before this one hears the guess.
            val start = CampaignProgress().withUnfinished(PUMPKIN, otherDraft)
            store.saved = start
            journey.setResumed(false)
            journey.setResumed(true)
            journey.draw(PUMPKIN.id)
            val better = otherDraft.copy(strokes = listOf(line(500f)))
            store.saved = CampaignProgress().withUnfinished(PUMPKIN, better)
            pass(3_000)
            journey.back()
            assertEquals(mapOf(PUMPKIN.id to better), checkNotNull(store.saved).unfinished)
        }

    @Test
    fun deletedJourneyStartsAnew() =
        journeyTest(FakeStore(ALMOST_DONE)) {
            openFarm()
            sketch(WHEELBARROW)
            store.saved = null
            journey.useMyDrawing()
            // Only the new picture is there, so nothing is finished.
            assertEquals(setOf(WHEELBARROW.id), checkNotNull(store.saved).placed.keys)
            assertEquals(setOf(WHEELBARROW.id), state.progress.placed.keys)
            assertEquals(FARM_SCENE, state.screen)
            assertEquals(CampaignSave.Idle, state.save)
            assertEquals(WHEELBARROW.id, state.landedPlaceId)
            assertNull(state.celebration)
        }

    @Test
    fun finishIsCelebratedOnce() =
        journeyTest(FakeStore(ALMOST_DONE)) {
            openFarm()
            sketch(PUMPKIN)
            store.saved = ALMOST_DONE.withPlaced(WHEELBARROW, placed(WHEELBARROW))
            journey.useMyDrawing()
            assertTrue(state.progress.isComplete(CampaignRoute.farm))
            assertNull(state.celebration)
        }

    @Test
    fun newerDraftSurvivesThePlacing() = journeyTest {
        openFarm()
        sketch(PUMPKIN)
        journey.setResumed(false)
        journey.setResumed(true)
        // The other window has begun a better pumpkin since this one was saved.
        val other = CampaignProgress().withUnfinished(PUMPKIN, otherDraft)
        store.saved = other
        journey.useMyDrawing()
        assertEquals(setOf(PUMPKIN.id), checkNotNull(store.saved).placed.keys)
        assertEquals(other.unfinished, checkNotNull(store.saved).unfinished)
        assertEquals(other.unfinished, state.progress.unfinished)
    }

    @Test
    fun deletionLeavesThePaperOpen() =
        journeyTest(FakeStore(ALMOST_DONE)) {
            openFarm()
            journey.draw(WHEELBARROW.id)
            drawLine()
            store.saved = null
            journey.setResumed(true)
            assertEquals(CampaignScreen.Drawing(WHEELBARROW.id), state.screen)
            assertEquals(1, journey.document.strokeCount)
            assertTrue(state.progress.placed.isEmpty())
        }

    @Test
    fun clearingKeepsTheNewerDraft() =
        journeyTest(FakeStore(CampaignProgress().withUnfinished(PUMPKIN, otherDraft))) {
            openFarm()
            journey.draw(PUMPKIN.id)
            journey.clear()
            val better = otherDraft.copy(strokes = otherDraft.strokes + line(500f))
            store.saved = CampaignProgress().withUnfinished(PUMPKIN, better)
            journey.back()
            assertEquals(mapOf(PUMPKIN.id to better), checkNotNull(store.saved).unfinished)
            // Without a newer drawing, clearing removes the old one.
            journey.draw(PUMPKIN.id)
            journey.clear()
            journey.back()
            assertTrue(checkNotNull(store.saved).unfinished.isEmpty())
        }
}
