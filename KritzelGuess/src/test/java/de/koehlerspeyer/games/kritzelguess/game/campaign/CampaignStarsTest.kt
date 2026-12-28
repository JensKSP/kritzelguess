/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.game.campaign

import de.koehlerspeyer.games.kritzelguess.game.GameConfig
import de.koehlerspeyer.games.kritzelguess.game.JourneyTally
import de.koehlerspeyer.games.kritzelguess.ml.DrawingDifficulty
import org.junit.Assert.assertEquals
import org.junit.Test

/** What a drawing earns, what stays at its place and what the player's hat hears of it. */
class CampaignStarsTest {
    private val farm = CampaignRoute.farm
    private val rules = CampaignAttempts(GameConfig())

    private fun paper(place: CampaignPlace) = rules.start(place, roundId = 1).attempt

    @Test
    fun paperShowsTheStars() {
        val empty = CampaignProgress()
        for ((place, count) in listOf(CARROT to 1, PUMPKIN to 2, RABBIT to 3)) {
            val paper = paper(place)
            assertEquals(count, paper.worth)
            assertEquals("The robot does not know it yet", 0, empty.paperStars(paper))
            assertEquals(count, empty.paperStars(paper.copy(guessedStrokes = 1)))
            val late = paper.copy(isTimeUp = true)
            assertEquals(1 to 0, late.worth to late.stars)
            assertEquals(1, empty.paperStars(late.copy(guessedStrokes = 1)))
        }
    }

    @Test
    fun starsAreNeverLost() {
        val best = filled(RABBIT)
        val redrawn = best.withPlaced(PUMPKIN, placed(PUMPKIN, PlacementOutcome.Chosen))
        assertEquals(3, redrawn.stars(PUMPKIN))
        assertEquals("pumpkin", redrawn.placed.getValue(PUMPKIN.id).promptId)
        // The paper of an easier drawing shows them as well.
        assertEquals(3, redrawn.paperStars(paper(CARROT)))
        assertEquals(3, redrawn.paperStars(paper(CARROT).copy(guessedStrokes = 1)))
    }

    @Test
    fun hatHearsOfStarsAndStops() {
        assertEquals(JourneyTally(), CampaignProgress().tally())
        assertEquals(JourneyTally(mostStars = 2), filled(SNAIL, CARROT, FOX).tally())
        assertEquals(JourneyTally(mostStars = 3), filled(RABBIT, PIG).tally())
        for (stop in CampaignRoute.stops) {
            val finished = filled(*stop.places.toTypedArray())
            assertEquals(JourneyTally(mostStars = 2, finishedStops = setOf(stop.id)), finished.tally())
            val everything = filled(*stop.places.map { it.atLevel(DrawingDifficulty.HARD) }.toTypedArray())
            assertEquals(18 to 18, everything.stars(stop) to stop.maxStars)
            val golden = JourneyTally(mostStars = 3, finishedStops = setOf(stop.id), goldenStops = setOf(stop.id))
            assertEquals(golden, everything.tally())
        }
        assertEquals(12, filled(*farm.places.toTypedArray()).stars(farm))
    }
}
