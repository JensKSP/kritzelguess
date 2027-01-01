/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.game.campaign

import de.koehlerspeyer.games.kritzelguess.drawing.DrawingSnapshot
import de.koehlerspeyer.games.kritzelguess.game.GameConfig
import de.koehlerspeyer.games.kritzelguess.game.GamePhase
import de.koehlerspeyer.games.kritzelguess.game.GuessAttempt
import de.koehlerspeyer.games.kritzelguess.ml.AnalysisRequest
import de.koehlerspeyer.games.kritzelguess.ml.AnalysisResult
import de.koehlerspeyer.games.kritzelguess.ml.Prediction
import de.koehlerspeyer.games.kritzelguess.ml.WritingDetection
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CampaignAttemptsTest {
    private val rules = CampaignAttempts(GameConfig())

    private fun running(place: CampaignPlace = CARROT, unfinished: UnfinishedDrawing? = null) =
        rules.setRunning(rules.start(place, roundId = 1, unfinished), isRunning = true, now = 0)

    private fun CampaignTurn.drawn(now: Long): CampaignTurn =
        rules.penUp(rules.penDown(this, now), strokeCount + 1, now)

    private fun CampaignTurn.answered(request: AnalysisRequest, result: AnalysisResult, now: Long): CampaignTurn =
        rules.analysis(turn = this, request = request, result = result, now = now)

    // The robot looks at the drawing as it is now.
    private fun CampaignTurn.analyzed(now: Long, vararg guesses: String): CampaignTurn =
        answered(question(now), result(guesses.toList()), now)

    private fun CampaignTurn.question(now: Long): AnalysisRequest {
        val token = attempt.round.token.copy(sampledAtElapsedMs = now)
        val strokes = listOf(line())
        return AnalysisRequest(
            token,
            DrawingSnapshot(strokes = strokes, revision = token.drawingRevision, editEpoch = token.editEpoch),
        )
    }

    private fun CampaignTurn.spoken() = attempt.round.guessHistory.map { it.label to it.elapsedMilliseconds }

    @Test
    fun everyPoolStartsLikeEasy() {
        for (place in listOf(CARROT, COW, CampaignRoute.farm.places.last())) {
            var turn = running(place).drawn(0).analyzed(100, "dog", "bird")
            turn = rules.tick(turn, 2_999)
            assertTrue(turn.spoken().isEmpty())
            turn = rules.tick(turn, 3_000)
            assertEquals(listOf("dog" to 3_000L), turn.spoken())
            turn = rules.tick(turn, 5_999)
            assertEquals(1, turn.spoken().size)
            turn = rules.tick(turn, 6_000)
            assertEquals(listOf("dog" to 3_000L, "bird" to 6_000L), turn.spoken())
            assertTrue(turn.attempt.isPaperOpen)
            assertFalse(turn.attempt.isGuessed)
        }
    }

    @Test
    fun weakMatchesAreNeverGuessed() {
        val drawn = running().drawn(0)
        val weak = result(emptyList()).copy(predictions = listOf(Prediction("carrot", .0199f)))
        var turn = drawn.answered(drawn.question(100), weak, 100)
        for (now in 0L..60_000L step 50) turn = rules.tick(turn, now)
        assertTrue(turn.spoken().isEmpty())
        assertFalse(turn.attempt.isGuessed)
        assertTrue(turn.attempt.isStuck)
    }

    @Test
    fun firstGuessWaitsForTheFirstLine() {
        // The player has read the card for ten seconds. The robot still gives the first lines their time.
        val turn = running().drawn(10_000).analyzed(10_100, "carrot")
        assertFalse(rules.tick(turn, 12_999).attempt.isGuessed)
        assertTrue(rules.tick(turn, 13_000).attempt.isGuessed)
        // The next lines do not put it off again.
        assertTrue(rules.tick(turn.drawn(11_000).analyzed(11_100, "carrot"), 13_000).attempt.isGuessed)
    }

    @Test
    fun correctGuessWithLiftedPen() {
        val waiting = running().drawn(0).drawn(50).analyzed(100, "carrot")
        assertFalse(rules.tick(waiting, 2_999).attempt.isGuessed)
        val guessed = rules.tick(waiting, 3_000).attempt
        assertEquals(2, guessed.guessedStrokes)
        // The paper waits until the player has answered the robot's cheer.
        assertTrue(guessed.isSuccessShown)
        assertFalse(guessed.isPaperOpen)
        assertTrue(guessed.copy(isSuccessShown = false).isPaperOpen)
        assertEquals(GamePhase.Recognized, guessed.round.phase)
    }

    @Test
    fun correctGuessWaitsForPen() {
        // The second line is still under the pen when the guess comes due.
        var turn = rules.penDown(running().drawn(0), 2_900)
        turn = turn.analyzed(3_000, "carrot")
        assertFalse(turn.attempt.isGuessed)
        assertTrue(turn.attempt.isPenDown)
        assertTrue(turn.attempt.isPaperOpen)
        turn = rules.inkAdded(turn, 3_050)
        // What the robot thinks of the longer line no longer matters.
        turn = rules.tick(turn.analyzed(3_100, "dog"), 9_000)
        assertFalse(turn.attempt.isGuessed)
        assertTrue(turn.spoken().isEmpty())
        val revision = turn.attempt.round.drawingRevision
        turn = rules.penUp(turn, 2, now = 9_050)
        val announced = turn.attempt
        assertEquals(2, announced.guessedStrokes)
        assertTrue(announced.isSuccessShown)
        assertFalse(announced.isPenDown)
        assertEquals("carrot", announced.round.guesses.single().label)
        assertEquals(revision, announced.round.drawingRevision)
    }

    @Test
    fun wrongGuessesDoNotWaitForThePen() {
        val turn = rules.penDown(running(), 0).analyzed(3_000, "dog")
        assertEquals(listOf("dog" to 3_000L), turn.spoken())
    }

    @Test
    fun successIsFinal() {
        var turn = running().drawn(0).analyzed(3_000, "carrot")
        turn = turn.copy(attempt = turn.attempt.copy(isSuccessShown = false))
        turn = turn.drawn(4_000).analyzed(4_100, "dog")
        turn = rules.tick(turn, 60_000)
        assertEquals(1, turn.attempt.guessedStrokes)
        assertEquals(listOf("carrot" to 3_000L), turn.spoken())
        // The robot neither cheers twice nor asks for help again.
        assertFalse(turn.attempt.isSuccessShown)
        assertFalse(turn.attempt.isStuck)
        assertTrue(turn.attempt.isPaperOpen)
        assertFalse(rules.setRunning(turn, isRunning = false, now = 60_000).attempt.isPaperOpen)
    }

    @Test
    fun stuckAfterFiveQuietSeconds() {
        val turn = running().drawn(1_000).analyzed(1_200)
        assertFalse(rules.tick(turn, 5_999).attempt.isStuck)
        val stuck = rules.tick(turn, 6_000).attempt
        assertTrue(stuck.isStuck)
        assertTrue(stuck.isHelpShown)
        assertTrue(stuck.isPaperOpen)
    }

    @Test
    fun inkChangeRestartsQuietTime() {
        val first = running().drawn(0).analyzed(100)
        val changes =
            listOf(
                first.drawn(4_999),
                rules.inkRemoved(first.drawn(100), strokeCount = 1, now = 4_999),
                rules.penUp(rules.penDown(first, 100), 2, now = 4_999),
            )
        for (changed in changes) {
            val turn = changed.analyzed(5_100)
            assertFalse(rules.tick(turn, 9_998).attempt.isStuck)
            assertTrue(rules.tick(turn, 9_999).attempt.isStuck)
        }
    }

    @Test
    fun stuckOnlyWhenTheRobotIsDone() {
        val drawn = running().drawn(0)
        // Not analyzed yet, or only an older drawing.
        assertFalse(rules.tick(drawn, 20_000).attempt.isStuck)
        assertFalse(rules.tick(drawn.analyzed(100).drawn(200), 20_000).attempt.isStuck)
        // Analyzed late, so the robot knows at once.
        assertTrue(drawn.analyzed(20_000).attempt.isStuck)
        // The pen rests on the paper.
        val resting = rules.penDown(drawn, 100).analyzed(200)
        assertFalse(rules.tick(resting, 20_000).attempt.isStuck)
        val lifted = rules.penUp(resting, 2, now = 20_000)
        assertFalse(rules.tick(lifted, 24_999).attempt.isStuck)
        assertTrue(rules.tick(lifted, 25_000).attempt.isStuck)
    }

    @Test
    fun waitingGuessesComeFirst() {
        var turn = running().drawn(0).analyzed(100, "dog", "bird", "fish")
        for (now in 150L..8_950L step 50) turn = rules.tick(turn, now)
        assertEquals(2, turn.spoken().size)
        assertFalse(turn.attempt.isStuck)
        turn = rules.tick(turn, 9_000)
        assertEquals(3, turn.spoken().size)
        // The last guess stays as long as the others before the help takes its place.
        assertFalse(rules.tick(turn, 11_999).attempt.isStuck)
        assertTrue(rules.tick(turn, 12_000).attempt.isStuck)
        // Words the robot has said before are no longer waiting.
        turn = turn.drawn(9_050).analyzed(9_100, "dog", "bird")
        assertFalse(rules.tick(turn, 14_049).attempt.isStuck)
        assertTrue(rules.tick(turn, 14_050).attempt.isStuck)
    }

    @Test
    fun blankPaperIsNeverStuck() {
        assertFalse(rules.tick(running(), 60_000).attempt.isStuck)
        val erased = rules.inkRemoved(running().drawn(0).analyzed(100), strokeCount = 0, now = 200)
        assertFalse(rules.tick(erased, 60_000).attempt.isStuck)
    }

    @Test
    fun newStrokeClosesTheHelp() {
        val stuck = rules.tick(running().drawn(0).analyzed(100), 5_000)
        val drawing = rules.penDown(stuck, 6_000).attempt
        assertFalse(drawing.isStuck)
        assertFalse(drawing.isHelpShown)
    }

    @Test
    fun closedHelpWaitsForNewInk() {
        val stuck = rules.tick(running().drawn(0).analyzed(100), 5_000)
        // Closed after the robot asked, and closed by a player who was faster than the robot.
        val fast = running().drawn(0).analyzed(100).withHelp(isShown = true).withHelp(isShown = false)
        for (closed in listOf(stuck.withHelp(isShown = false), rules.tick(fast, 5_000))) {
            assertTrue(closed.attempt.isStuck)
            assertFalse(closed.attempt.isHelpShown)
            // Nothing changes in a pause, and the player has already answered.
            val paused = rules.setRunning(closed, isRunning = false, now = 6_000)
            assertTrue(paused.attempt.isStuck)
            val back = rules.setRunning(paused, isRunning = true, now = 7_000)
            assertFalse(rules.tick(back, 30_000).attempt.isHelpShown)
            val changed = closed.drawn(31_000).analyzed(31_100)
            assertTrue(rules.tick(changed, 36_000).attempt.isHelpShown)
        }
    }

    @Test
    fun pauseStopsTheQuietTime() {
        val turn = running().drawn(0).analyzed(100)
        val paused = rules.setRunning(turn, isRunning = false, now = 4_000)
        assertFalse(rules.tick(paused, 60_000).attempt.isStuck)
        val resumed = rules.setRunning(paused, isRunning = true, now = 60_000)
        // The paper invalidates the drawing in a pause, so the robot has to look at it again.
        val round = resumed.attempt.round.run { copy(drawingRevision = drawingRevision + 1) }
        val changed = resumed.copy(attempt = resumed.attempt.copy(round = round))
        assertFalse(rules.tick(changed, 70_000).attempt.isStuck)
        val analyzed = changed.analyzed(60_100)
        assertFalse(rules.tick(analyzed, 60_999).attempt.isStuck)
        assertTrue(rules.tick(analyzed, 61_000).attempt.isStuck)
    }

    @Test
    fun lateAnswersNeverCount() {
        val drawn = running().drawn(0)
        val question = drawn.question(3_000)
        val right = result(listOf("carrot"))
        val erased = rules.inkRemoved(drawn, strokeCount = 0, now = 3_100)
        val redrawn = erased.drawn(3_200)
        val next = rules.setRunning(rules.start(CARROT, roundId = 2), isRunning = true, now = 3_100).drawn(3_200)
        val paused = rules.setRunning(drawn, isRunning = false, now = 3_100)
        for (turn in listOf(erased, redrawn, next, paused)) {
            assertEquals(turn, turn.answered(question, right, 4_000))
        }
        // The same answer counts for the drawing it was given for.
        assertTrue(drawn.answered(question, right, 4_000).attempt.isGuessed)
    }

    // What the robot sees in its last look was drawn in time. Once the time is up, no answer counts.
    @Test
    fun answersCountUntilTheTimeIsUp() {
        val drawn = running(PUMPKIN).drawn(0)
        val right = result(listOf("pumpkin"))
        val late = drawn.answered(drawn.question(59_000), right, now = 60_010)
        assertEquals(2, late.attempt.stars)
        val looking = rules.tick(drawn, 60_050)
        assertTrue(looking.attempt.isLastLook)
        assertEquals(2, looking.answered(drawn.question(59_000), right, now = 64_000).attempt.stars)
        val end = 60_050 + LAST_LOOK_MS
        assertEquals("The tick is late", looking, looking.answered(drawn.question(59_000), right, now = end))
        val timeUp = rules.tick(looking, end)
        assertTrue(timeUp.attempt.isTimeUp && !timeUp.attempt.isLastLook)
        assertEquals(timeUp, timeUp.answered(drawn.question(59_000), right, now = 65_100))
    }

    @Test
    fun guessesGoOnWhereTheyStopped() {
        val earlier = listOf(GuessAttempt("dog", .4f, 3_000), GuessAttempt("ant", .1f, 9_000))
        val unfinished = UnfinishedDrawing(CARROT.promptId, strokes = listOf(line()), guesses = earlier)
        var turn = running(unfinished = unfinished)
        assertEquals(2, turn.attempt.round.guessAttempts)
        turn = rules.tick(turn.analyzed(100, "bird"), 2_999)
        assertEquals(2, turn.spoken().size)
        turn = rules.tick(turn, 3_000)
        assertEquals(listOf("dog" to 3_000L, "ant" to 9_000L, "bird" to 12_000L), turn.spoken())
        // The robot is stuck as long after its last guess as in a new drawing.
        assertFalse(rules.tick(turn, 4_900).attempt.isStuck)
    }

    @Test
    fun unfinishedSuccessContinues() {
        val strokes = listOf(line(1f), line(2f), line(3f))
        val turn = running(unfinished = UnfinishedDrawing("carrot", strokes, guessedStrokes = 2))
        assertEquals(2, turn.attempt.guessedStrokes)
        assertEquals(3, turn.strokeCount)
        assertTrue(turn.attempt.isPaperOpen)
        assertFalse(rules.tick(turn.analyzed(4_000, "dog"), 60_000).attempt.isStuck)
        // A place that asks for something else by now needs a new guess for the same strokes.
        val renamed = running(unfinished = UnfinishedDrawing("hamster", strokes, guessedStrokes = 2))
        assertNull(renamed.attempt.guessedStrokes)
        assertEquals(3, renamed.strokeCount)
    }

    @Test
    fun writingDoesNotCloseThePaper() {
        val drawn = running().drawn(0)
        val writing = result(emptyList(), WritingDetection.Detected)
        assertTrue(drawn.answered(drawn.question(3_000), writing, 3_000).attempt.isPaperOpen)
    }

    @Test
    fun blankPaperIsANewDrawing() {
        val said = listOf(GuessAttempt("dog", .1f, 3_000), GuessAttempt("bird", .1f, 6_000))
        val known = running(unfinished = UnfinishedDrawing("carrot", listOf(line()), guesses = said))
        assertEquals(said, known.attempt.round.guessHistory)
        val blank = rules.inkRemoved(known, strokeCount = 0, now = 100).attempt
        assertEquals(emptyList<GuessAttempt>(), blank.round.guessHistory)
    }

    @Test
    fun doneHurriesTheRobot() {
        var turn = running().drawn(0).analyzed(100, "dog", "bird").withCheck(200)
        assertTrue(turn.attempt.isChecking)
        assertTrue(rules.tick(turn, 199 + CHECK_INTERVAL_MS).spoken().isEmpty())
        for (step in 1..2) turn = rules.tick(turn, 200 + step * CHECK_INTERVAL_MS)
        assertEquals(listOf("dog" to 1_000L, "bird" to 1_800L), turn.spoken())
        // The last guess can be read before the choices take its place.
        assertFalse(rules.tick(turn, 2_599).attempt.isHelpShown)
        val stuck = rules.tick(turn, 2_600).attempt
        assertTrue(stuck.isHelpShown)
        assertFalse(stuck.isChecking)
    }

    @Test
    fun doneWaitsForTheAnswer() {
        // The robot has not looked at the last line yet.
        val turn = running().drawn(0).withCheck(100)
        assertTrue(rules.tick(turn, 4_000).attempt.isChecking)
        assertTrue(rules.tick(turn, 4_000).analyzed(4_100, "carrot").attempt.isGuessed)
        assertTrue(rules.tick(turn, 4_000).analyzed(4_100).attempt.isHelpShown)
    }

    @Test
    fun doneAsksAStuckRobotAtOnce() {
        val closed = rules.tick(running().drawn(0).analyzed(100), 5_000).withHelp(isShown = false)
        assertTrue(closed.withCheck(6_000).attempt.isHelpShown)
        // Nothing to look at, a line that is not finished and a drawing that the robot knows.
        val blank = running()
        val drawing = rules.penDown(running().drawn(0), 100)
        val known = running().drawn(0).analyzed(3_000, "carrot")
        for (turn in listOf(blank, drawing, known)) assertEquals(turn, turn.withCheck(4_000))
    }

    @Test
    fun newInkEndsTheCheck() {
        val checking = running().drawn(0).analyzed(100, "dog").withCheck(200)
        assertFalse(rules.penDown(checking, 300).attempt.isChecking)
        assertFalse(rules.inkRemoved(checking, strokeCount = 0, now = 300).attempt.isChecking)
    }

    @Test
    fun blankPaperForgetsGuesses() {
        val sketch = UnfinishedDrawing("carrot", listOf(line()), guesses = listOf(GuessAttempt("dog", .1f, 3_000)))
        val back = running(unfinished = sketch)
        assertEquals(listOf("dog"), back.attempt.round.guessHistory.map { it.label })
        val blank = rules.inkRemoved(back, strokeCount = 0, now = 100)
        assertTrue(blank.attempt.round.guessHistory.isEmpty())
    }
}
