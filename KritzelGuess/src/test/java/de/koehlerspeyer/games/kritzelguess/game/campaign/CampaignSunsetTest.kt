/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.game.campaign

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** The day at the farm across its three drawings: what uses it up, what it costs and how the next one begins. */
class CampaignSunsetTest {
    private val farm = CampaignRoute.farm

    // Ink that the robot cannot name. A new line now and then keeps the help away, which would stop the sun.
    private fun CampaignHarness.scribble(ms: Long) {
        repeat((ms / LINE_MS).toInt()) {
            drawLine()
            pass(LINE_MS)
        }
    }

    @Test
    fun oneDayForAllDrawings() = journeyTest {
        openFarm()
        journey.draw(RABBIT.id)
        pass(20_000)
        scribble(40_000)
        journey.back()
        assertEquals(40_000, state.progress.daylightUsedMs(farm))
        // Nothing is lost on the way to another place or while the scene shows.
        pass(60_000)
        journey.draw(PIG.id)
        assertEquals(40_000, attempt.daylightUsedMs)
        scribble(20_000)
        journey.setResumed(false)
        assertEquals(60_000, checkNotNull(store.saved).daylightUsedMs(farm))
        journey.setResumed(true)
        scribble(4_000)
        journey.back()
        assertEquals(64_000, checkNotNull(store.saved).daylightUsedMs(farm))
    }

    @Test
    fun nightUntilANewDay() =
        journeyTest(FakeStore(CampaignProgress().withDaylight(farm, DAY_MS - 4_000))) {
            openFarm()
            journey.draw(RABBIT.id)
            scribble(6_000)
            assertTrue(attempt.hasSunJustSet)
            // The sun does not rise while the player draws.
            journey.startNewDay()
            journey.back()
            assertTrue(state.progress.isNight(farm))
            assertTrue(state.progress.unfinished.getValue(RABBIT.id).isLate)
            journey.startNewDay()
            assertFalse(state.progress.isNight(farm))
            assertFalse(checkNotNull(store.saved).isNight(farm))
            // The rabbit from yesterday keeps its one star. A new drawing has all three again.
            journey.draw(RABBIT.id)
            assertEquals(1, attempt.starsInReach)
            journey.back()
            journey.draw(PIG.id)
            assertEquals(MAX_STARS, attempt.starsInReach)
        }

    @Test
    fun dayCannotStartEarly() =
        journeyTest(FakeStore(CampaignProgress().withDaylight(farm, 90_000))) {
            openFarm()
            journey.startNewDay()
            assertEquals(90_000, state.progress.daylightUsedMs(farm))
        }

    @Test
    fun leavingBringsNoFreshGuesses() = journeyTest {
        recognizer.guesses = listOf("dog", "bird", "fish", "ant", "owl", "rabbit")
        openFarm()
        journey.draw(RABBIT.id)
        drawLine()
        pass(12_000)
        assertEquals(listOf("dog", "bird", "fish", "ant"), attempt.round.guessHistory.map { it.label })
        journey.back()
        journey.draw(RABBIT.id)
        pass(3_000)
        // The robot goes on with the words it has not said yet.
        assertEquals("owl", attempt.round.guessHistory.last().label)
        pass(3_000)
        assertTrue(attempt.isGuessed)
        assertEquals(2, attempt.stars)
        // The stars of a guessed drawing wait with it.
        journey.back()
        journey.draw(RABBIT.id)
        assertEquals(2, attempt.stars)
        journey.seeInScene()
        journey.placeDrawing()
        assertEquals(2, checkNotNull(store.saved).stars(farm))
    }

    @Test
    fun finishedStageBringsMorning() =
        journeyTest(FakeStore(filled(RABBIT, PIG).withDaylight(farm, DAY_MS))) {
            openFarm()
            recognizer.guesses = listOf("cat")
            journey.draw(CAT.id)
            drawLine()
            pass(3_000)
            assertEquals(1, attempt.stars)
            journey.seeInScene()
            journey.placeDrawing()
            val celebration = checkNotNull(state.celebration)
            assertEquals(CampaignStage.Discover, celebration.stage)
            // Five of six stars: the farm goes on, the village has to wait.
            assertEquals(null, celebration.opened)
            assertFalse(state.progress.isNight(farm))
        }

    private companion object {
        const val LINE_MS = 2_000L
    }
}
