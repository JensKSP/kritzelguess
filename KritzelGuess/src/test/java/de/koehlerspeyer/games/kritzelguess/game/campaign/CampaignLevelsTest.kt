/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.game.campaign

import de.koehlerspeyer.games.kritzelguess.ml.DrawingDifficulty
import de.koehlerspeyer.games.kritzelguess.ml.EngineStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** One star for an easy drawing, two for a medium one, three for a difficult one, and the clock of the last two. */
class CampaignLevelsTest {
    private val farm = CampaignRoute.farm

    private val CampaignHarness.saved
        get() = checkNotNull(store.saved)

    private fun CampaignHarness.open(place: CampaignPlace) {
        openFarm()
        journey.draw(place.id)
        journey.chooseLevel(place.level)
        journey.startDrawing()
        recognizer.guesses = listOf(place.promptId)
    }

    private fun CampaignHarness.guess() {
        drawLine()
        pass(3_000)
        assertTrue(attempt.isGuessed)
    }

    @Test
    fun everyPlaceHasThreeDrawings() {
        val places = CampaignRoute.stops.flatMap { it.places }
        assertEquals(36, places.size)
        places.forEach { place ->
            assertEquals(place.id, DrawingDifficulty.entries.toList(), place.choices.map { it.level })
            assertEquals("Medium is proposed", DrawingDifficulty.MEDIUM, place.level)
            place.choices.forEach { choice ->
                val chosen = place.atLevel(choice.level)
                assertEquals(choice.promptId to place.id, chosen.promptId to chosen.id)
                assertEquals(choice.pool, chosen.pool)
                assertEquals(chosen, place.showing(choice.promptId))
            }
            assertNull(place.showing("submarine"))
        }
    }

    @Test
    fun levelsEarnTheirStars() {
        for ((place, count) in listOf(CARROT to 1, PUMPKIN to 2, RABBIT to 3)) {
            journeyTest {
                open(place)
                assertEquals(count, attempt.worth)
                guess()
                assertEquals(count, state.progress.paperStars(attempt))
                journey.placeDrawing()
                assertEquals(count, saved.stars(PUMPKIN))
                assertEquals(place.promptId, saved.placed.getValue(PUMPKIN.id).promptId)
            }
        }
    }

    @Test
    fun ownDrawingEarnsNothing() = journeyTest {
        open(RABBIT)
        drawLine()
        journey.useMyDrawing()
        assertEquals(0, saved.stars(farm))
        assertEquals("It still fills the place", 1, saved.picturesIn(farm))
    }

    @Test
    fun hardestDrawingCounts() =
        journeyTest(FakeStore(filled(RABBIT))) {
            open(CARROT)
            guess()
            journey.placeDrawing()
            assertEquals(3, saved.stars(PUMPKIN))
            assertEquals("The newest drawing shows", "carrot", saved.placed.getValue(PUMPKIN.id).promptId)
        }

    @Test
    fun lastLevelIsProposedNext() = journeyTest {
        openFarm()
        journey.draw(PUMPKIN.id)
        assertTrue(attempt.isChoosing)
        assertEquals("pumpkin", attempt.place.promptId)
        // Looking at another level decides nothing yet.
        journey.chooseLevel(DrawingDifficulty.HARD)
        assertTrue(attempt.isChoosing)
        assertEquals("rabbit", attempt.place.promptId)
        assertEquals(DrawingDifficulty.MEDIUM, state.progress.level)
        journey.back()
        journey.draw(PUMPKIN.id)
        assertEquals("pumpkin", attempt.place.promptId)
        journey.chooseLevel(DrawingDifficulty.EASY)
        journey.startDrawing()
        assertFalse(attempt.isChoosing)
        journey.back()
        journey.draw(PIG.id)
        assertEquals("bucket", attempt.place.promptId)
        assertEquals(DrawingDifficulty.EASY, state.progress.level)
    }

    @Test
    fun begunDrawingKeepsItsLevel() = journeyTest {
        open(RABBIT)
        recognizer.guesses = emptyList()
        drawLine()
        // Nobody loses a drawing by choosing another one.
        journey.chooseLevel(DrawingDifficulty.EASY)
        assertEquals("rabbit" to 1, attempt.place.promptId to journey.document.strokeCount)
        journey.back()
        journey.draw(OWL.id)
        journey.chooseLevel(DrawingDifficulty.EASY)
        journey.startDrawing()
        journey.back()
        journey.draw(RABBIT.id)
        assertEquals("rabbit", attempt.place.promptId)
        assertFalse("It goes on at once", attempt.isChoosing)
    }

    @Test
    fun clockStartsWithTheFirstLine() = journeyTest {
        open(PUMPKIN)
        recognizer.guesses = emptyList()
        pass(30_000)
        assertEquals("Reading takes no time", 60_000, attempt.round.roundTimeLeftMs)
        assertNull(attempt.deadlineMs)
        drawLine()
        pass(10_000)
        assertEquals(50_000, attempt.round.roundTimeLeftMs)
        // It stands still while the app is away.
        journey.setResumed(false)
        pass(30_000)
        assertNull(attempt.deadlineMs)
        journey.setResumed(true)
        pass(10_000)
        assertEquals(40_000, attempt.round.roundTimeLeftMs)
        // Rubbing everything out does not stop it.
        journey.undo()
        pass(10_000)
        assertEquals(30_000, attempt.round.roundTimeLeftMs)
    }

    @Test
    fun easyDrawingHasNoClock() = journeyTest {
        open(CARROT)
        recognizer.guesses = emptyList()
        drawLine()
        assertFalse(attempt.hasClock)
        pass(300_000)
        assertFalse(attempt.isTimeUp)
        recognizer.guesses = listOf("carrot")
        guess()
        assertEquals(1, attempt.stars)
    }

    @Test
    fun exampleWaitsForTheEnd() = journeyTest {
        listOf(PUMPKIN, PUMPKIN.atLevel(DrawingDifficulty.HARD)).forEach { place ->
            open(place)
            recognizer.guesses = emptyList()
            assertFalse(looksAtExample())
            drawLine()
            assertFalse(looksAtExample())
            pass(60_000)
            assertTrue(attempt.isTimeUp)
            assertTrue("The time is over", looksAtExample())
            // The next try is like the first one.
            journey.chooseLevel(place.level)
            assertFalse(attempt.isExampleShown)
            assertFalse(looksAtExample())
            journey.startDrawing()
            recognizer.guesses = listOf(place.promptId)
            guess()
            assertTrue("The robot knows it", looksAtExample())
            journey.placeDrawing()
        }
    }

    @Test
    fun easyExampleIsAlwaysThere() = journeyTest {
        open(CARROT)
        assertTrue(looksAtExample())
        journey.showExample(false)
        drawLine()
        assertTrue(looksAtExample())
    }

    private fun CampaignHarness.looksAtExample(): Boolean {
        journey.showExample(true)
        return attempt.isExampleShown
    }

    @Test
    fun clockStopsWithTheSuccess() = journeyTest {
        open(PUMPKIN)
        guess()
        val left = attempt.round.roundTimeLeftMs
        assertTrue("$left ms", left in 56_000..57_100)
        journey.keepDrawing()
        // The drawing can become as beautiful as the player likes.
        drawLine(300f)
        pass(300_000)
        assertEquals(left, attempt.round.roundTimeLeftMs)
        journey.placeDrawing()
        assertEquals(2, saved.stars(PUMPKIN))
    }

    @Test
    fun lateDrawingEarnsOneStar() = journeyTest {
        open(RABBIT)
        recognizer.guesses = emptyList()
        drawLine()
        pass(59_900)
        assertFalse(attempt.isTimeUpShown)
        pass(100)
        assertTrue(attempt.isTimeUpShown && attempt.isTimeUp)
        assertFalse(attempt.isPaperOpen || attempt.isHelpShown)
        assertEquals("The drawing stays", 1, journey.document.strokeCount)
        // The robot waits for the answer.
        recognizer.guesses = listOf("rabbit")
        pass(20_000)
        assertFalse(attempt.isGuessed)
        journey.keepDrawing()
        assertTrue(attempt.isPaperOpen)
        assertEquals(1, attempt.worth)
        guess()
        journey.placeDrawing()
        assertEquals(1, saved.stars(PUMPKIN))
    }

    @Test
    fun startingOverBringsTheTimeBack() = journeyTest {
        open(RABBIT)
        recognizer.guesses = emptyList()
        drawLine()
        pass(60_000)
        journey.chooseLevel(DrawingDifficulty.HARD)
        assertTrue(journey.document.isEmpty && attempt.isChoosing)
        assertEquals(3 to 60_000L, attempt.worth to attempt.round.roundTimeLeftMs)
        journey.startDrawing()
        recognizer.guesses = listOf("rabbit")
        guess()
        assertEquals(3, attempt.stars)
    }

    @Test
    fun clearingBringsTheTimeBack() = journeyTest {
        open(PUMPKIN)
        recognizer.guesses = emptyList()
        drawLine()
        pass(40_000)
        journey.clear()
        assertTrue(journey.document.isEmpty && attempt.isChoosing)
        assertEquals(60_000, attempt.round.roundTimeLeftMs)
        journey.undo()
        assertTrue("The old drawing is gone for good", journey.document.isEmpty)
    }

    @Test
    fun leavingKeepsTheTime() = journeyTest {
        open(PUMPKIN)
        recognizer.guesses = emptyList()
        drawLine()
        pass(45_000)
        journey.back()
        assertEquals(45_000L, saved.unfinished.getValue(PUMPKIN.id).usedMs)
        journey.draw(PUMPKIN.id)
        pass(30_000)
        assertEquals("It waits for the next line", 15_000, attempt.round.roundTimeLeftMs)
        drawLine(300f)
        pass(15_000)
        assertTrue(attempt.isTimeUpShown)
        journey.back()
        // The time is over for good, also after a break.
        journey.draw(PUMPKIN.id)
        assertTrue(attempt.isPaperOpen && attempt.isTimeUp)
        recognizer.guesses = listOf("pumpkin")
        guess()
        assertEquals(1, attempt.stars)
    }

    @Test
    fun heldGuessBeatsTheClock() = journeyTest {
        open(PUMPKIN)
        recognizer.guesses = emptyList()
        drawLine()
        pass(55_000)
        journey.begin(300f, 300f)
        recognizer.guesses = listOf("pumpkin")
        journey.point(400f, 400f)
        // The robot knows it, but the pen is still on the paper when the time ends.
        pass(20_000)
        journey.finish()
        assertTrue(attempt.isGuessed && attempt.isSuccessShown)
        assertFalse(attempt.isTimeUp)
        assertEquals(2, attempt.stars)
    }

    @Test
    fun timeEndsUnderThePen() = journeyTest {
        open(PUMPKIN)
        recognizer.guesses = emptyList()
        journey.begin(300f, 300f)
        journey.point(400f, 400f)
        pass(60_000)
        assertTrue(attempt.isTimeUpShown)
        assertFalse(journey.document.hasActiveStroke || attempt.isPenDown)
        assertEquals(1, journey.document.strokeCount)
    }

    @Test
    fun clockWaitsForTheEngine() = journeyTest {
        open(PUMPKIN)
        recognizer.guesses = emptyList()
        drawLine()
        pass(10_000)
        recognizer.status.value = EngineStatus.Failed(IllegalStateException("lost"))
        pass(120_000)
        assertFalse(attempt.isTimeUp)
        recognizer.status.value = engineReady()
        pass(1_000)
        assertEquals(49_000, attempt.round.roundTimeLeftMs)
    }
}
