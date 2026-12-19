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
    private val otherDraft = UnfinishedDrawing("rabbit", listOf(line(), line(300f)))

    private fun CampaignHarness.preview(place: CampaignPlace) {
        journey.draw(place.id)
        drawLine()
        journey.useMyDrawing()
    }

    @Test
    fun untouchedPaperChangesNothing() = journeyTest {
        openFarm()
        journey.draw(RABBIT.id)
        val other = CampaignProgress().withUnfinished(RABBIT, otherDraft)
        store.saved = other
        journey.back()
        assertEquals(other.unfinished, checkNotNull(store.saved).unfinished)
        assertEquals(other.unfinished, state.progress.unfinished)
        // The same goes for a drawing that came back and was only looked at.
        journey.draw(RABBIT.id)
        val better = otherDraft.copy(strokes = listOf(line(500f)))
        store.saved = CampaignProgress().withUnfinished(RABBIT, better)
        journey.setResumed(false)
        journey.back()
        assertEquals(mapOf(RABBIT.id to better), state.progress.unfinished)
    }

    @Test
    fun deletedJourneyStaysDeleted() =
        journeyTest(FakeStore(filled(RABBIT, PIG, CAT))) {
            openFarm()
            preview(COW)
            store.saved = null
            journey.placeDrawing()
            assertTrue(store.saved?.placed.orEmpty().isEmpty())
            assertTrue(state.progress.placed.isEmpty())
            assertEquals(FARM_SCENE, state.screen)
            assertEquals(CampaignSave.Idle, state.save)
            assertNull(state.preview)
            assertNull(state.celebration)
            // What is open can be drawn again.
            preview(RABBIT)
            journey.placeDrawing()
            assertEquals(setOf(RABBIT.id), state.progress.placed.keys)
        }

    @Test
    fun stampIsCelebratedOnce() =
        journeyTest(FakeStore(filled(RABBIT, PIG))) {
            openFarm()
            preview(RABBIT)
            store.saved = filled(RABBIT, PIG, CAT)
            journey.placeDrawing()
            assertEquals(setOf(RABBIT.id, PIG.id, CAT.id), state.progress.placed.keys)
            assertNull(state.celebration)
        }
}
