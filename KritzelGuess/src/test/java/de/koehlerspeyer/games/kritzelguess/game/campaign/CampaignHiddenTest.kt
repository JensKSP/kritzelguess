/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.game.campaign

import de.koehlerspeyer.games.kritzelguess.ml.DrawingDifficulty
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Every picture hides one more drawing. It is a present for whoever finds it, and nobody misses anything without it.
 */
class CampaignHiddenTest {
    private val ladder = checkNotNull(CampaignRoute.farm.hidden)

    @Test
    fun everyPictureHidesOneDrawing() {
        val hidden = CampaignRoute.stops.map { checkNotNull(it.hidden) }
        assertEquals(listOf("ladder", "clock", "button", "heart", "anchor", "candle"), hidden.map { it.promptId })
        CampaignRoute.stops.zip(hidden).forEach { (stop, extra) ->
            assertTrue(extra.isExtra)
            assertFalse(extra in stop.places)
            assertNull("Nobody has to hurry", extra.level.timeLimitMs)
            DrawingDifficulty.entries.forEach { assertEquals(extra, extra.atLevel(it)) }
        }
    }

    @Test
    fun extraCountsForNothing() {
        val found = CampaignProgress().withPlaced(ladder, placed(ladder))
        assertEquals(0 to 0, found.picturesIn(CampaignRoute.farm) to found.stars(CampaignRoute.farm))
        val almost = ALMOST_DONE.withPlaced(ladder, placed(ladder))
        assertFalse(almost.isComplete(CampaignRoute.farm))
        assertEquals(setOf("farm"), almost.openedStops)
        assertNull(celebration(place = ladder, before = ALMOST_DONE, after = almost))
        // The farm is finished without the ladder, and with it nothing changes.
        val done = ALMOST_DONE.withPlaced(WHEELBARROW, placed(WHEELBARROW))
        assertTrue(done.isComplete(CampaignRoute.farm))
        val more = done.withPlaced(ladder, placed(ladder))
        assertEquals(done.tally(), more.tally())
        assertNull(celebration(place = ladder, before = done, after = more))
    }

    @Test
    fun extraIsDrawnWithoutHurry() = journeyTest {
        openFarm()
        journey.draw(ladder.id)
        assertEquals(ladder, attempt.place)
        assertTrue(attempt.isChoosing)
        journey.startDrawing()
        assertFalse(attempt.hasClock)
        assertEquals("The game still proposes medium", DrawingDifficulty.MEDIUM, state.progress.level)
        recognizer.guesses = listOf("ladder")
        drawLine()
        pass(90_000)
        assertTrue(attempt.isGuessed)
        journey.placeDrawing()
        assertEquals(FARM_SCENE, state.screen)
        assertEquals(ladder.id, state.landedPlaceId)
        assertEquals("ladder", checkNotNull(store.saved).placed.getValue(ladder.id).promptId)
        // It comes into the collection like every drawing.
        assertEquals("ladder", news.last().recognized?.promptId)
    }

    @Test
    fun unfinishedExtraWaits() = journeyTest {
        openFarm()
        journey.draw(ladder.id)
        drawLine()
        journey.back()
        assertNotNull(checkNotNull(store.saved).unfinished[ladder.id])
        journey.draw(ladder.id)
        assertFalse("It goes on at once", attempt.isChoosing)
        assertFalse(journey.document.isEmpty)
    }

    @Test
    fun closedPictureKeepsItsSecret() {
        val clock = checkNotNull(CampaignRoute.stops[1].hidden)
        assertNull(CampaignProgress().openPlace(clock.id))
        assertEquals(clock, CampaignProgress(openedStops = setOf("village")).openPlace(clock.id))
    }
}
