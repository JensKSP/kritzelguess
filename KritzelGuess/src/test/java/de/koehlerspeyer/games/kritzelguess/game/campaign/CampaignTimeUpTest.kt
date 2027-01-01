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

/** The end of the time: the last line, the robot's last look and the way back to the drawing. */
class CampaignTimeUpTest {
    private val CampaignHarness.saved
        get() = checkNotNull(store.saved)

    // The clock runs on paper with one line that the robot does not know.
    private fun CampaignHarness.openUnknown(place: CampaignPlace = RABBIT) {
        openFarm()
        journey.draw(place.id)
        journey.chooseLevel(place.level)
        journey.startDrawing()
        drawLine()
    }

    // The robot sees something new just before the end, but answers only after the time.
    private fun CampaignHarness.drawAtTheEnd() {
        pass(59_900)
        recognizer.isAnswering = false
        drawLine(300f)
        pass(200)
    }

    @Test
    fun lastLookEarnsAllStars() = journeyTest {
        openUnknown()
        drawAtTheEnd()
        assertTrue(attempt.isLastLook && attempt.isChecking)
        assertFalse(attempt.isTimeUp || attempt.isPaperOpen)
        assertEquals(0, attempt.round.roundTimeLeftMs)
        pass(2_000)
        recognizer.guesses = listOf("rabbit")
        recognizer.answer()
        assertTrue(attempt.isGuessed && attempt.isSuccessShown)
        assertFalse(attempt.isTimeUp || attempt.isLastLook)
        assertEquals(3, attempt.stars)
        journey.placeDrawing()
        assertEquals(3, saved.stars(PUMPKIN))
    }

    // Android may close the app while the robot still celebrates.
    @Test
    fun lastLookKeepsItsStars() {
        val store = FakeStore()
        journeyTest(store) {
            openUnknown()
            drawAtTheEnd()
            recognizer.guesses = listOf("rabbit")
            recognizer.answer()
            journey.setResumed(false)
        }
        journeyTest(store) {
            openFarm()
            journey.draw(PUMPKIN.id)
            assertTrue(attempt.isGuessed)
            assertEquals(3, attempt.stars)
        }
    }

    @Test
    fun lastLookWaitsForTheReturn() {
        val store = FakeStore()
        journeyTest(store) {
            openUnknown()
            drawAtTheEnd()
            journey.setResumed(false)
        }
        for ((guess, stars) in listOf("rabbit" to 3, "dog" to 0)) {
            journeyTest(FakeStore(store.saved)) {
                openFarm()
                recognizer.guesses = listOf(guess)
                journey.draw(PUMPKIN.id)
                // There is no time for another line.
                journey.begin(x = 500f, y = 300f)
                assertFalse(journey.document.hasActiveStroke)
                assertTrue(attempt.isLastLook)
                pass(4_000)
                assertEquals(stars, attempt.stars)
                assertEquals(stars == 0, attempt.isTimeUpShown)
            }
        }
    }

    @Test
    fun lastLookSaysWhatIsLeft() = journeyTest {
        openUnknown()
        drawAtTheEnd()
        recognizer.guesses = listOf("dog", "bird")
        recognizer.answer()
        assertEquals(listOf("dog"), attempt.round.guessHistory.map { it.label })
        assertFalse(attempt.isTimeUp)
        pass(CHECK_INTERVAL_MS)
        assertEquals(listOf("dog", "bird"), attempt.round.guessHistory.map { it.label })
        assertFalse("The last word can be read", attempt.isTimeUp)
        pass(CHECK_INTERVAL_MS + 50)
        assertTrue(attempt.isTimeUp && attempt.isTimeUpShown)
        assertFalse(attempt.isHelpShown || attempt.isLastLook || attempt.isChecking)
    }

    @Test
    fun lastLookEndsWithoutAnAnswer() = journeyTest {
        openUnknown()
        drawAtTheEnd()
        pass(LAST_LOOK_MS - 300)
        assertTrue(attempt.isLastLook)
        pass(300)
        assertTrue(attempt.isTimeUpShown)
        recognizer.guesses = listOf("rabbit")
        recognizer.answer()
        assertFalse("Too late", attempt.isGuessed)
    }

    @Test
    fun nothingNewNeedsNoLook() = journeyTest {
        openUnknown()
        pass(60_000)
        assertTrue(attempt.isTimeUpShown)
    }

    @Test
    fun blankPaperNeedsNoLook() = journeyTest {
        openUnknown()
        pass(59_900)
        recognizer.isAnswering = false
        journey.undo()
        pass(100)
        assertTrue(attempt.isTimeUpShown)
        journey.chooseLevel(DrawingDifficulty.HARD)
        assertNull("There is nothing to bring back", attempt.replaced)
    }

    @Test
    fun lastLineCanBeFinished() = journeyTest {
        openUnknown()
        pass(59_000)
        journey.begin(300f, 300f)
        pass(2_000)
        assertTrue(attempt.isPenDown && attempt.isPaperOpen)
        assertFalse(attempt.isLastLook || attempt.isTimeUp)
        journey.point(400f, 400f)
        recognizer.isAnswering = false
        journey.finish()
        // The time is over, so nobody begins another line.
        journey.begin(x = 500f, y = 300f)
        assertFalse(journey.document.hasActiveStroke)
        pass(50)
        assertTrue(attempt.isLastLook)
        journey.begin(x = 500f, y = 300f)
        journey.undo()
        assertEquals(2, journey.document.strokeCount)
        pass(200)
        val seen = recognizer.requests.last().drawing
        val line = seen.strokes.map { stroke -> stroke.points.map { it.x } }
        assertEquals("The robot sees the whole line", listOf(listOf(100f, 150f), listOf(300f, 400f)), line)
        recognizer.guesses = listOf("rabbit")
        recognizer.answer()
        assertEquals(3, attempt.stars)
    }

    @Test
    fun endlessLineIsCut() = journeyTest {
        openUnknown()
        pass(59_000)
        journey.begin(300f, 300f)
        journey.point(400f, 400f)
        pass(1_000 + LAST_LINE_MS - 50)
        assertTrue(attempt.isPenDown)
        pass(50)
        assertFalse(journey.document.hasActiveStroke || attempt.isPenDown)
        assertEquals(2, journey.document.strokeCount)
        assertTrue(attempt.isTimeUpShown)
    }

    @Test
    fun endlessKnownLineIsCut() = journeyTest {
        openUnknown()
        pass(50_000)
        recognizer.guesses = listOf("rabbit")
        journey.begin(300f, 300f)
        journey.point(400f, 400f)
        pass(10_000 + LAST_LINE_MS - 50)
        assertFalse("The pen is still down", attempt.isGuessed)
        pass(50)
        assertEquals(3, attempt.stars)
    }

    // The time ends between two ticks. Only the next one closes the paper.
    @Test
    fun lateFingerChangesNothing() = journeyTest {
        openBetweenTicks()
        pass(60_005)
        journey.begin(x = 300f, y = 300f)
        journey.undo()
        journey.clear()
        assertFalse(journey.document.hasActiveStroke)
        assertEquals(1, journey.document.strokeCount)
        assertFalse("The tick is still to come", attempt.isTimeUp)
    }

    @Test
    fun lateMoveLeavesNoInk() = journeyTest {
        openBetweenTicks()
        pass(59_000)
        journey.begin(x = 300f, y = 300f)
        pass(1_000 + LAST_LINE_MS + 5)
        assertTrue("The tick is still to come", journey.document.hasActiveStroke)
        val version = journey.document.version.value
        journey.point(x = 500f, y = 300f)
        assertEquals(version, journey.document.version.value)
    }

    @Test
    fun breakBetweenTicksGrantsNoLine() = journeyTest {
        openBetweenTicks()
        pass(60_005)
        journey.setResumed(false)
        assertEquals(59_999L, saved.unfinished.getValue(PUMPKIN.id).usedMs)
        journey.setResumed(true)
        assertTrue(attempt.isLastLook)
    }

    private fun CampaignHarness.openBetweenTicks() {
        openFarm()
        journey.draw(PUMPKIN.id)
        journey.chooseLevel(DrawingDifficulty.HARD)
        journey.startDrawing()
        pass(25)
        drawLine()
    }

    @Test
    fun eraserStopsWithTheTime() = journeyTest {
        openUnknown()
        pass(59_900)
        journey.toggleEraser()
        journey.begin(900f, 900f)
        pass(100)
        assertFalse(journey.document.hasActiveStroke)
        assertTrue(attempt.isTimeUpShown)
    }

    @Test
    fun pauseStartsTheLookAgain() = journeyTest {
        openUnknown()
        drawAtTheEnd()
        pass(LAST_LOOK_MS - 500)
        journey.setResumed(false)
        recognizer.answer()
        pass(60_000)
        assertFalse(attempt.isTimeUp)
        recognizer.guesses = listOf("rabbit")
        journey.setResumed(true)
        pass(1_000)
        assertFalse("It looks at the drawing", attempt.isTimeUp)
        recognizer.answer()
        assertEquals(3, attempt.stars)
    }

    @Test
    fun lastLookWaitsForTheEngine() = journeyTest {
        openUnknown()
        drawAtTheEnd()
        recognizer.status.value = EngineStatus.Loading
        recognizer.answer()
        pass(60_000)
        assertFalse(attempt.isPaperOpen || attempt.isTimeUp)
        // Nobody has to wait for a robot that does not come back.
        recognizer.status.value = EngineStatus.Failed(IllegalStateException("lost"))
        journey.finishDrawing()
        assertTrue(attempt.isHelpShown)
        recognizer.guesses = listOf("rabbit")
        recognizer.isAnswering = true
        recognizer.status.value = engineReady()
        pass(200)
        assertEquals(3, attempt.stars)
    }

    @Test
    fun undoBringsTheDrawingBack() = journeyTest {
        openUnknown()
        drawLine(300f)
        pass(60_000)
        journey.chooseLevel(DrawingDifficulty.HARD)
        // Looking at another level changes nothing about it.
        journey.chooseLevel(DrawingDifficulty.EASY)
        journey.startDrawing()
        assertTrue(journey.document.isEmpty && attempt.isUndoAvailable(journey.document))
        journey.undo()
        assertEquals("rabbit" to 2, attempt.place.promptId to journey.document.strokeCount)
        // It goes on without a clock.
        assertTrue(attempt.isPaperOpen && attempt.isTimeUp)
        assertFalse(attempt.isTimeUpShown || attempt.isChoosing)
        assertNull(attempt.replaced)
        recognizer.guesses = listOf("rabbit")
        pass(4_000)
        assertEquals(1, attempt.stars)
    }

    // Android may close the app while the paper is blank. Whoever leaves the paper gives the drawing up.
    @Test
    fun breakKeepsTheOldDrawing() {
        val store = FakeStore()
        journeyTest(store) {
            openUnknown()
            pass(60_000)
            journey.chooseLevel(DrawingDifficulty.HARD)
            journey.setResumed(false)
            assertEquals(1, saved.unfinished.getValue(PUMPKIN.id).strokes.size)
            journey.setResumed(true)
            assertTrue(journey.document.isEmpty && attempt.isUndoAvailable(journey.document))
            journey.back()
            assertTrue(saved.unfinished.isEmpty())
        }
    }

    @Test
    fun closedScreenKeepsTheOldDrawing() {
        val store = FakeStore()
        journeyTest(store) {
            openUnknown()
            pass(60_000)
            journey.chooseLevel(DrawingDifficulty.HARD)
            journey.setResumed(false)
            journey.leave()
        }
        journeyTest(store) {
            journey.setResumed(true)
            journey.open(CampaignScreen.Drawing(PUMPKIN.id))
            assertEquals("rabbit" to 1, attempt.place.promptId to journey.document.strokeCount)
            assertTrue(attempt.isPaperOpen && attempt.isTimeUp)
        }
    }

    @Test
    fun undoNeedsNoRobot() = journeyTest {
        openUnknown()
        pass(60_000)
        journey.chooseLevel(DrawingDifficulty.HARD)
        recognizer.status.value = EngineStatus.Failed(IllegalStateException("lost"))
        assertTrue(attempt.isUndoAvailable(journey.document))
        journey.undo()
        assertEquals(1, journey.document.strokeCount)
    }

    @Test
    fun newLineReplacesTheDrawing() = journeyTest {
        openUnknown()
        pass(60_000)
        journey.chooseLevel(DrawingDifficulty.HARD)
        journey.startDrawing()
        drawLine()
        assertNull(attempt.replaced)
        journey.undo()
        assertTrue(journey.document.isEmpty)
        assertFalse(attempt.isUndoAvailable(journey.document))
        assertTrue("The new try keeps its clock", attempt.isTimed)
    }
}
