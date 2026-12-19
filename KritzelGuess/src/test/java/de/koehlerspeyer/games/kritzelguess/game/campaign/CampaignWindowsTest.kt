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
    fun guessBelongsToItsLines() =
        journeyTest(FakeStore(CampaignProgress().withUnfinished(RABBIT, otherDraft))) {
            recognizer.guesses = listOf("rabbit")
            openFarm()
            journey.draw(RABBIT.id)
            pass(3_000)
            journey.setResumed(false)
            val guessed = otherDraft.copy(guessedStrokes = 2, stars = MAX_STARS)
            assertEquals(mapOf(RABBIT.id to guessed), checkNotNull(store.saved).unfinished)
            journey.setResumed(true)
            journey.back()
            // This time the other window draws on before this one hears the guess.
            val start = CampaignProgress().withUnfinished(RABBIT, otherDraft)
            store.saved = start
            journey.setResumed(false)
            journey.setResumed(true)
            journey.draw(RABBIT.id)
            val better = otherDraft.copy(strokes = listOf(line(500f)))
            store.saved = CampaignProgress().withUnfinished(RABBIT, better)
            pass(3_000)
            journey.back()
            assertEquals(mapOf(RABBIT.id to better), checkNotNull(store.saved).unfinished)
        }

    @Test
    fun closedPlaceTakesNoDraft() =
        journeyTest(FakeStore(filled(RABBIT, PIG, CAT))) {
            openFarm()
            journey.draw(COW.id)
            drawLine()
            store.saved = null
            journey.useMyDrawing()
            assertTrue(store.saved?.unfinished.orEmpty().isEmpty())
            journey.placeDrawing()
            assertTrue(store.saved?.unfinished.orEmpty().isEmpty())
            assertTrue(state.progress.unfinished.isEmpty())
            assertEquals(FARM_SCENE, state.screen)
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

    @Test
    fun newerDraftSurvivesThePreview() {
        val other = CampaignProgress().withUnfinished(RABBIT, otherDraft)
        val answers = listOf<(CampaignHarness) -> Unit>({ it.journey.placeDrawing() }, { it.journey.drawAgain() })
        answers.forEach { answer ->
            journeyTest {
                openFarm()
                preview(RABBIT)
                store.saved = other
                answer(this)
                assertEquals(other.unfinished, checkNotNull(store.saved).unfinished)
                assertEquals(other.unfinished, state.progress.unfinished)
            }
        }
    }

    @Test
    fun closedPlaceShowsNoPaper() {
        val returns = listOf<(CampaignHarness) -> Unit>({ it.journey.setResumed(true) }, { it.journey.drawAgain() })
        returns.forEach { comeBack ->
            journeyTest(FakeStore(filled(RABBIT, PIG, CAT))) {
                openFarm()
                preview(COW)
                store.saved = null
                comeBack(this)
                assertEquals(FARM_SCENE, state.screen)
                assertNull(state.attempt)
                assertNull(state.preview)
                assertTrue(journey.document.isEmpty)
                // What is open can still be drawn.
                journey.draw(RABBIT.id)
                assertEquals(CampaignScreen.Drawing(RABBIT.id), state.screen)
            }
        }
        journeyTest(FakeStore(filled(RABBIT, PIG, CAT))) {
            openFarm()
            journey.draw(COW.id)
            store.saved = null
            journey.setResumed(true)
            assertEquals(FARM_SCENE, state.screen)
        }
    }

    @Test
    fun clearingKeepsTheNewerDraft() =
        journeyTest(FakeStore(CampaignProgress().withUnfinished(RABBIT, otherDraft))) {
            openFarm()
            journey.draw(RABBIT.id)
            journey.clear()
            val better = otherDraft.copy(strokes = otherDraft.strokes + line(500f))
            store.saved = CampaignProgress().withUnfinished(RABBIT, better)
            journey.back()
            assertEquals(mapOf(RABBIT.id to better), checkNotNull(store.saved).unfinished)
            // Without a newer drawing, clearing removes the old one.
            journey.draw(RABBIT.id)
            journey.clear()
            journey.back()
            assertTrue(checkNotNull(store.saved).unfinished.isEmpty())
        }

    @Test
    fun drawAgainStartsBlank() = journeyTest {
        openFarm()
        preview(RABBIT)
        val other = CampaignProgress().withUnfinished(RABBIT, otherDraft.copy(guessedStrokes = 2))
        store.saved = other
        journey.setResumed(false)
        journey.setResumed(true)
        journey.drawAgain()
        assertEquals(CampaignScreen.Drawing(RABBIT.id), state.screen)
        assertTrue(journey.document.isEmpty)
        assertEquals(false, state.attempt?.isGuessed)
        assertEquals(other.unfinished, checkNotNull(store.saved).unfinished)
        // Only something new takes its place.
        drawLine()
        journey.back()
        assertEquals(1, checkNotNull(store.saved).unfinished.getValue(RABBIT.id).strokes.size)
    }
}
