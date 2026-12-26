/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.game.campaign

import de.koehlerspeyer.games.kritzelguess.ml.EngineStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The paper of an open place: the robot's guesses, undo, help and the state of the engine. */
class CampaignDrawingTest {
    @Test
    fun guessLeavesThePaperOpen() = journeyTest {
        recognizer.guesses = listOf("rabbit")
        openFarm()
        journey.draw(RABBIT.id)
        drawLine()
        pass(2_999)
        assertFalse(attempt.isGuessed)
        pass(51)
        assertEquals(1, attempt.guessedStrokes)
        assertTrue(attempt.isSuccessShown)
        val questions = recognizer.requests.size
        journey.keepDrawing()
        assertFalse(attempt.isSuccessShown)
        drawLine(300f)
        drawLine(500f)
        pass(60_000)
        assertEquals(3, journey.document.strokeCount)
        assertEquals(questions, recognizer.requests.size)
        assertFalse(attempt.isStuck)
        // Undo stops at the drawing the robot recognized, and clear does nothing.
        repeat(5) { journey.undo() }
        assertEquals(1, journey.document.strokeCount)
        assertFalse(attempt.isUndoAvailable(journey.document))
        journey.clear()
        assertEquals(1, journey.document.strokeCount)
        assertTrue(attempt.isGuessed)
    }

    @Test
    fun heldGuessKeepsTheLine() = journeyTest {
        recognizer.guesses = listOf("rabbit")
        openFarm()
        journey.draw(RABBIT.id)
        drawLine()
        journey.begin(300f, 300f)
        pass(4_000)
        assertFalse(attempt.isGuessed)
        assertTrue(journey.document.hasActiveStroke)
        // A second opinion about the longer line is not asked for.
        recognizer.guesses = listOf("dog")
        journey.point(400f, 400f)
        pass(4_000)
        journey.point(500f, 500f)
        journey.finish()
        assertEquals(2, attempt.guessedStrokes)
        val strokes = journey.document.snapshot().strokes
        assertEquals(listOf(2, 3), strokes.map { it.points.size })
        assertEquals("rabbit", attempt.round.guesses.single().label)
    }

    @Test
    fun undoAndClearBeforeTheGuess() = journeyTest {
        openFarm()
        journey.draw(RABBIT.id)
        assertFalse(attempt.isUndoAvailable(journey.document))
        drawLine()
        drawLine(300f)
        assertTrue(attempt.isUndoAvailable(journey.document))
        journey.undo()
        assertEquals(1, journey.document.strokeCount)
        journey.clear()
        assertTrue(journey.document.isEmpty)
        pass(60_000)
        assertFalse(attempt.isStuck)
    }

    @Test
    fun lateAnswersAreIgnored() = journeyTest {
        recognizer.guesses = listOf("rabbit")
        recognizer.isAnswering = false
        openFarm()
        journey.draw(RABBIT.id)
        val drawAgain = {
            journey.useMyDrawing()
            journey.drawAgain()
        }
        for (erase in listOf(journey::undo, journey::clear, drawAgain)) {
            drawLine()
            pass(5_000)
            assertTrue(recognizer.isBusy)
            erase()
            drawLine(300f)
            recognizer.answer()
            assertFalse(attempt.isGuessed)
            journey.clear()
        }
        // The same goes for a drawing at another place.
        drawLine()
        pass(5_000)
        journey.back()
        journey.draw(PIG.id)
        drawLine()
        recognizer.guesses = listOf("pig")
        recognizer.answer()
        assertFalse(attempt.isGuessed)
        assertTrue(attempt.round.guessHistory.isEmpty())
    }

    @Test
    fun stuckRobotOffersHelpOnce() = journeyTest {
        openFarm()
        journey.draw(RABBIT.id)
        drawLine()
        pass(4_950)
        assertFalse(attempt.isStuck)
        pass(50)
        assertTrue(attempt.isStuck)
        assertTrue(attempt.isHelpShown)
        journey.closeHelp()
        // Leaving the app does not bring the help back for the same drawing.
        journey.setResumed(false)
        assertTrue(attempt.isStuck)
        journey.setResumed(true)
        pass(30_000)
        assertTrue(attempt.isStuck)
        assertFalse(attempt.isHelpShown)
        drawLine(300f)
        assertFalse(attempt.isStuck)
        pass(5_000)
        assertTrue(attempt.isHelpShown)
        journey.begin(500f, 500f)
        assertFalse(attempt.isHelpShown)
    }

    @Test
    fun helpWorksOnBlankPaper() = journeyTest {
        openFarm()
        journey.draw(RABBIT.id)
        journey.openHelp()
        assertTrue(attempt.isHelpShown)
        assertFalse(attempt.isStuck)
        journey.showExample(true)
        assertTrue(attempt.isExampleShown)
        journey.showExample(false)
        assertFalse(attempt.isExampleShown)
        // Blank paper cannot fill a place.
        journey.useMyDrawing()
        assertEquals(CampaignScreen.Drawing(RABBIT.id), state.screen)
        journey.closeHelp()
        assertFalse(attempt.isHelpShown)
    }

    @Test
    fun robotWaitsWhileTheAppIsAway() = journeyTest {
        recognizer.guesses = listOf("dog")
        openFarm()
        journey.draw(RABBIT.id)
        drawLine()
        pass(2_000)
        journey.setResumed(false)
        assertFalse(attempt.isPaperOpen)
        pass(60_000)
        assertTrue(attempt.round.guessHistory.isEmpty())
        journey.setResumed(true)
        assertTrue(attempt.isPaperOpen)
        pass(950)
        assertTrue(attempt.round.guessHistory.isEmpty())
        pass(50)
        assertEquals("dog", attempt.round.guessHistory.single().label)
    }

    @Test
    fun leavingTheAppLiftsThePen() = journeyTest {
        recognizer.guesses = listOf("rabbit")
        openFarm()
        journey.draw(RABBIT.id)
        journey.begin(100f, 100f)
        pass(4_000)
        assertFalse(attempt.isGuessed)
        journey.setResumed(false)
        assertFalse(attempt.isPaperOpen)
        assertEquals(1, attempt.guessedStrokes)
        assertEquals(1, store.saved?.unfinished?.get(RABBIT.id)?.guessedStrokes)
        journey.setResumed(true)
        assertTrue(attempt.isPaperOpen)
        assertTrue(attempt.isSuccessShown)
    }

    @Test
    fun lostEngineKeepsTheDrawing() = journeyTest {
        openFarm()
        journey.draw(RABBIT.id)
        journey.begin(100f, 100f)
        recognizer.status.value = EngineStatus.Failed(IllegalStateException("lost"))
        assertEquals(CampaignEngine.Unavailable, state.engine)
        assertFalse(journey.document.hasActiveStroke)
        assertFalse(attempt.isPaperOpen)
        assertEquals(1, journey.document.strokeCount)
        pass(60_000)
        assertFalse(attempt.isStuck)
        journey.retryEngine()
        assertEquals(1, engineRequests)
        recognizer.status.value = EngineStatus.Loading
        assertEquals(CampaignEngine.Loading, state.engine)
        pass(60_000)
        assertFalse(attempt.isStuck)
        recognizer.guesses = listOf("rabbit")
        recognizer.status.value = engineReady()
        assertTrue(attempt.isPaperOpen)
        pass(3_000)
        assertTrue(attempt.isGuessed)
        // A recognized drawing can be finished and placed without the engine.
        recognizer.status.value = EngineStatus.Failed(IllegalStateException("lost again"))
        drawLine(300f)
        assertEquals(2, journey.document.strokeCount)
        journey.seeInScene()
        journey.placeDrawing()
        val placed = state.progress.placed.getValue(RABBIT.id)
        assertEquals(2, placed.strokes.size)
    }

    @Test
    fun nothingStartsWithoutEngine() =
        journeyTest(FakeStore(filled(RABBIT))) {
            recognizer.status.value = EngineStatus.Failed(IllegalStateException("missing"))
            openFarm()
            journey.draw(PIG.id)
            journey.draw(RABBIT.id)
            assertEquals(FARM_SCENE, state.screen)
            assertNull(state.attempt)
            assertEquals(setOf(RABBIT.id), state.progress.placed.keys)
        }

    @Test
    fun demoNeverEarnsProgress() = journeyTest {
        recognizer.guesses = listOf("rabbit")
        recognizer.status.value = engineReady(isDemo = true)
        openFarm()
        assertEquals(CampaignEngine.Unavailable, state.engine)
        journey.draw(RABBIT.id)
        assertEquals(FARM_SCENE, state.screen)
        // The demo takes over while the real engine still owes an answer.
        recognizer.status.value = engineReady()
        recognizer.isAnswering = false
        journey.draw(RABBIT.id)
        drawLine()
        pass(5_000)
        recognizer.status.value = engineReady(isDemo = true)
        recognizer.answer()
        pass(60_000)
        assertFalse(attempt.isGuessed)
        journey.useMyDrawing()
        assertEquals(CampaignScreen.Drawing(RABBIT.id), state.screen)
        assertTrue(state.progress.placed.isEmpty())
    }

    @Test
    fun tickerRunsOnlyWhileDrawing() = journeyTest {
        // Each step ends only if nothing is scheduled any more.
        openFarm()
        idle()
        journey.draw(RABBIT.id)
        drawLine()
        journey.useMyDrawing()
        assertEquals(CampaignScreen.Preview(RABBIT.id), state.screen)
        idle()
        journey.back()
        journey.setResumed(false)
        idle()
        journey.setResumed(true)
        recognizer.guesses = listOf("rabbit")
        drawLine()
        pass(3_000)
        assertTrue(attempt.isGuessed)
        idle()
        journey.leave()
        idle()
    }
}
