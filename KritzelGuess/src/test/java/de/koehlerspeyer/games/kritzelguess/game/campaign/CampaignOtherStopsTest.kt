/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.game.campaign

import de.koehlerspeyer.games.kritzelguess.ml.DrawingDifficulty
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Every stop plays by the same rules as the farm. */
class CampaignOtherStopsTest {
    private val everywhere = CampaignProgress(openedStops = CampaignRoute.stops.map { it.id }.toSet())

    private val CampaignHarness.saved
        get() = checkNotNull(store.saved)

    @Test
    fun levelsEarnTheirStarsEverywhere() =
        journeyTest(FakeStore(everywhere)) {
            CampaignRoute.stops.forEach { stop ->
                stop.places.zip(DrawingDifficulty.entries + DrawingDifficulty.entries).forEach { (place, level) ->
                    val chosen = place.atLevel(level)
                    open(stop)
                    journey.draw(place.id)
                    assertTrue("${place.id} has no choice", attempt.isChoosing)
                    journey.chooseLevel(level)
                    journey.startDrawing()
                    assertEquals(chosen, attempt.place)
                    assertEquals(chosen.promptId, level != DrawingDifficulty.EASY, attempt.hasClock)
                    recognizer.guesses = listOf(chosen.promptId)
                    drawLine()
                    pass(3_000)
                    assertTrue(chosen.promptId, attempt.isGuessed)
                    journey.placeDrawing()
                    assertEquals(chosen.promptId, level.stars, saved.stars(place))
                    if (state.celebration != null) journey.closeCelebration()
                }
                assertEquals("One star is enough to go on", 12, saved.stars(stop))
                assertTrue(saved.isComplete(stop))
            }
        }

    @Test
    fun oneStarOpensTheWay() {
        val easy = FOREST.places.map { it.atLevel(DrawingDifficulty.EASY) }
        val almostDone =
            easy.dropLast(1).fold(everywhere.copy(openedStops = setOf("farm", FOREST.id))) { drawn, place ->
                drawn.withPlaced(place, placed(place))
            }
        journeyTest(FakeStore(almostDone)) {
            open(FOREST)
            journey.draw(easy.last().id)
            journey.chooseLevel(DrawingDifficulty.EASY)
            journey.startDrawing()
            recognizer.guesses = listOf(easy.last().promptId)
            drawLine()
            pass(3_000)
            journey.placeDrawing()
            assertEquals(CampaignCelebration(FOREST, opened = CampaignRoute.stop("lake")), state.celebration)
            assertEquals(6, state.progress.stars(FOREST))
        }
    }

    @Test
    fun leavingKeepsTheGuesses() =
        journeyTest(FakeStore(everywhere)) {
            recognizer.guesses = listOf("dog", "bird", "snail")
            open(FOREST)
            journey.draw(SNAIL.id)
            drawLine()
            pass(6_000)
            assertEquals(listOf("dog", "bird"), attempt.round.guessHistory.map { it.label })
            journey.back()
            journey.draw(SNAIL.id)
            assertFalse("It goes on at once", attempt.isChoosing)
            pass(3_000)
            // The robot goes on with the word it has not said yet, and what it knows comes into the picture.
            assertTrue(attempt.isGuessed)
            journey.back()
            assertEquals(2, saved.stars(SNAIL))
            assertEquals(SNAIL.id, state.landedPlaceId)
        }

    @Test
    fun everyKnownPictureIsNews() =
        journeyTest(FakeStore(everywhere)) {
            open(FOREST)
            recognizer.guesses = listOf("snail")
            journey.draw(SNAIL.id)
            pass(20_000)
            // Reading the card is no drawing time.
            drawLine()
            pass(3_000)
            journey.placeDrawing()
            journey.draw(FOX.id)
            drawLine()
            journey.useMyDrawing()
            val placed = news.filter { it.place != null }
            assertEquals(listOf(SNAIL, FOX), placed.map { it.place })
            assertEquals(3_000L, placed.first().recognized?.drawnMs)
            assertEquals("snail", placed.first().recognized?.promptId)
            assertNull("The robot did not know the fox", placed.last().recognized)
        }
}
