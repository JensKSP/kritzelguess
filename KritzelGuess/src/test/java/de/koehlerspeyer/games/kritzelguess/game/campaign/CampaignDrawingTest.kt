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

/** The paper of an open place: the robot's guesses, undo, help and the state of the engine. */
class CampaignDrawingTest {
    @Test
    fun guessLeavesThePaperOpen() = journeyTest {
        recognizer.guesses = listOf("pumpkin")
        openFarm()
        journey.draw(PUMPKIN.id)
        drawLine()
        pass(2_999)
        assertFalse(attempt.isGuessed)
        pass(51)
        assertEquals(1, attempt.guessedStrokes)
        assertTrue(attempt.isSuccessShown)
        val questions = recognizer.requests.size
        // Whoever is still drawing cannot miss it.
        drawLine(300f)
        journey.undo()
        assertTrue(attempt.isSuccessShown)
        assertEquals(1, journey.document.strokeCount)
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
        recognizer.guesses = listOf("pumpkin")
        openFarm()
        journey.draw(PUMPKIN.id)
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
        assertEquals("pumpkin", attempt.round.guesses.single().label)
    }

    @Test
    fun undoAndClearBeforeTheGuess() = journeyTest {
        openFarm()
        journey.draw(PUMPKIN.id)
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
    fun eraserMakesAnotherDrawing() = journeyTest {
        recognizer.guesses = listOf("pumpkin")
        recognizer.isAnswering = false
        openFarm()
        journey.draw(PUMPKIN.id)
        journey.toggleEraser()
        assertFalse("blank paper has nothing to rub out", journey.document.isEraser)
        drawLine()
        drawLine(300f)
        pass(5_000)
        assertTrue(recognizer.isBusy)
        journey.toggleEraser()
        drawLine(300f)
        assertEquals(1, journey.document.strokeCount)
        // The robot had looked at the drawing from before.
        recognizer.answer()
        assertFalse(attempt.isGuessed)
        journey.undo()
        assertEquals(2, journey.document.strokeCount)
        recognizer.isAnswering = true
        pass(5_000)
        assertTrue(attempt.isGuessed)
        assertFalse(journey.document.isEraser)
        journey.keepDrawing()
        journey.toggleEraser()
        assertFalse("a guessed drawing can only grow", journey.document.isEraser)
    }

    @Test
    fun lateAnswersAreIgnored() = journeyTest {
        recognizer.guesses = listOf("pumpkin")
        recognizer.isAnswering = false
        openFarm()
        journey.draw(PUMPKIN.id)
        for (erase in listOf(journey::undo, journey::clear)) {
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
        journey.draw(PUMPKIN.id)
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
    fun blankPaperOffersTheExample() = journeyTest {
        openFarm()
        journey.draw(PUMPKIN.id)
        journey.chooseLevel(DrawingDifficulty.EASY)
        journey.startDrawing()
        // There is nothing to look at yet.
        journey.finishDrawing()
        assertFalse(attempt.isChecking)
        assertFalse(attempt.isHelpShown)
        journey.showExample(true)
        assertTrue(attempt.isExampleShown)
        journey.showExample(false)
        assertFalse(attempt.isExampleShown)
        // Blank paper cannot fill a place.
        journey.useMyDrawing()
        assertEquals(CampaignScreen.Drawing(PUMPKIN.id), state.screen)
        assertTrue(state.progress.placed.isEmpty())
    }

    @Test
    fun doneBringsTheAnswerSooner() = journeyTest {
        recognizer.guesses = listOf("dog", "pumpkin")
        openFarm()
        journey.draw(PUMPKIN.id)
        drawLine()
        pass(100)
        journey.finishDrawing()
        assertTrue(attempt.isChecking)
        pass(CHECK_INTERVAL_MS)
        assertEquals("dog", attempt.round.guessHistory.last().label)
        assertFalse(attempt.isGuessed)
        pass(CHECK_INTERVAL_MS)
        assertTrue(attempt.isGuessed)
        assertFalse(attempt.isChecking)
        assertTrue(attempt.isSuccessShown)
        // The robot knows it already, so there is nothing left to ask.
        journey.keepDrawing()
        journey.finishDrawing()
        assertFalse(attempt.isHelpShown)
    }

    @Test
    fun doneWithoutRobotOffersHelp() = journeyTest {
        openFarm()
        journey.draw(PUMPKIN.id)
        drawLine()
        recognizer.status.value = EngineStatus.Failed(IllegalStateException("lost"))
        journey.finishDrawing()
        assertTrue(attempt.isHelpShown)
        journey.useMyDrawing()
        assertEquals(PlacementOutcome.Chosen, state.progress.placed.getValue(PUMPKIN.id).outcome)
    }

    @Test
    fun lostRobotEndsTheCheck() = journeyTest {
        recognizer.isAnswering = false
        openFarm()
        journey.draw(PUMPKIN.id)
        drawLine()
        journey.finishDrawing()
        assertTrue(attempt.isChecking)
        recognizer.status.value = EngineStatus.Failed(IllegalStateException("lost"))
        assertFalse(attempt.isChecking)
        assertTrue(attempt.isHelpShown)
        journey.useMyDrawing()
        assertEquals(PlacementOutcome.Chosen, state.progress.placed.getValue(PUMPKIN.id).outcome)
    }

    @Test
    fun robotWaitsWhileTheAppIsAway() = journeyTest {
        recognizer.guesses = listOf("dog")
        openFarm()
        journey.draw(PUMPKIN.id)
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
        recognizer.guesses = listOf("pumpkin")
        openFarm()
        journey.draw(PUMPKIN.id)
        journey.begin(100f, 100f)
        pass(4_000)
        assertFalse(attempt.isGuessed)
        journey.setResumed(false)
        assertFalse(attempt.isPaperOpen)
        assertEquals(1, attempt.guessedStrokes)
        assertEquals(1, store.saved?.unfinished?.get(PUMPKIN.id)?.guessedStrokes)
        journey.setResumed(true)
        // The cheer waits for the player's return.
        assertTrue(attempt.isSuccessShown)
        journey.keepDrawing()
        assertTrue(attempt.isPaperOpen)
    }

    @Test
    fun lostEngineKeepsTheDrawing() = journeyTest {
        openFarm()
        journey.draw(PUMPKIN.id)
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
        recognizer.guesses = listOf("pumpkin")
        recognizer.status.value = engineReady()
        assertTrue(attempt.isPaperOpen)
        pass(3_000)
        assertTrue(attempt.isGuessed)
        // A recognized drawing can be finished and placed without the engine.
        recognizer.status.value = EngineStatus.Failed(IllegalStateException("lost again"))
        journey.keepDrawing()
        drawLine(300f)
        assertEquals(2, journey.document.strokeCount)
        journey.placeDrawing()
        val placed = state.progress.placed.getValue(PUMPKIN.id)
        assertEquals(2, placed.strokes.size)
    }

    @Test
    fun nothingStartsWithoutEngine() =
        journeyTest(FakeStore(filled(PUMPKIN))) {
            recognizer.status.value = EngineStatus.Failed(IllegalStateException("missing"))
            openFarm()
            journey.draw(PIG.id)
            journey.draw(PUMPKIN.id)
            assertEquals(FARM_SCENE, state.screen)
            assertNull(state.attempt)
            assertEquals(setOf(PUMPKIN.id), state.progress.placed.keys)
        }

    @Test
    fun demoNeverEarnsProgress() = journeyTest {
        recognizer.guesses = listOf("pumpkin")
        recognizer.status.value = engineReady(isDemo = true)
        openFarm()
        assertEquals(CampaignEngine.Unavailable, state.engine)
        journey.draw(PUMPKIN.id)
        assertEquals(FARM_SCENE, state.screen)
        // The demo takes over while the real engine still owes an answer.
        recognizer.status.value = engineReady()
        recognizer.isAnswering = false
        journey.draw(PUMPKIN.id)
        drawLine()
        pass(5_000)
        recognizer.status.value = engineReady(isDemo = true)
        recognizer.answer()
        pass(60_000)
        assertFalse(attempt.isGuessed)
        journey.useMyDrawing()
        assertEquals(CampaignScreen.Drawing(PUMPKIN.id), state.screen)
        assertTrue(state.progress.placed.isEmpty())
    }

    @Test
    fun tickerRunsOnlyWhileDrawing() = journeyTest {
        // Each step ends only if nothing is scheduled any more.
        openFarm()
        idle()
        journey.draw(PUMPKIN.id)
        drawLine()
        journey.useMyDrawing()
        assertEquals(FARM_SCENE, state.screen)
        idle()
        journey.draw(PUMPKIN.id)
        journey.setResumed(false)
        idle()
        journey.setResumed(true)
        recognizer.guesses = listOf("pumpkin")
        drawLine()
        pass(3_000)
        assertTrue(attempt.isGuessed)
        idle()
        journey.leave()
        idle()
    }
}
