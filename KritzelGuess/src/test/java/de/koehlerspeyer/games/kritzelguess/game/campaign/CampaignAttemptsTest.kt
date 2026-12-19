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

    private fun running(place: CampaignPlace = RABBIT, unfinished: UnfinishedDrawing? = null) =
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
    fun everyStageStartsLikeEasy() {
        for (place in listOf(RABBIT, COW, CampaignRoute.farm.places.last())) {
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
        val weak = result(emptyList()).copy(predictions = listOf(Prediction("rabbit", .0199f)))
        var turn = drawn.answered(drawn.question(100), weak, 100)
        for (now in 0L..60_000L step 50) turn = rules.tick(turn, now)
        assertTrue(turn.spoken().isEmpty())
        assertFalse(turn.attempt.isGuessed)
        assertTrue(turn.attempt.isStuck)
    }

    @Test
    fun correctGuessWithLiftedPen() {
        val waiting = running().drawn(0).drawn(50).analyzed(100, "rabbit")
        assertFalse(rules.tick(waiting, 2_999).attempt.isGuessed)
        val guessed = rules.tick(waiting, 3_000).attempt
        assertEquals(2, guessed.guessedStrokes)
        assertTrue(guessed.isSuccessShown)
        assertTrue(guessed.isPaperOpen)
        assertEquals(GamePhase.Recognized, guessed.round.phase)
    }

    @Test
    fun correctGuessWaitsForPen() {
        // The second line is still under the pen when the guess comes due.
        var turn = rules.penDown(running().drawn(0), 2_900)
        turn = turn.analyzed(3_000, "rabbit")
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
        assertEquals("rabbit", announced.round.guesses.single().label)
        assertEquals(revision, announced.round.drawingRevision)
    }

    @Test
    fun wrongGuessesDoNotWaitForThePen() {
        val turn = rules.penDown(running(), 100).analyzed(3_000, "dog")
        assertEquals(listOf("dog" to 3_000L), turn.spoken())
    }

    @Test
    fun successIsFinal() {
        var turn = running().drawn(0).analyzed(3_000, "rabbit")
        turn = turn.drawn(4_000).analyzed(4_100, "dog")
        turn = rules.tick(turn, 60_000)
        assertEquals(1, turn.attempt.guessedStrokes)
        assertEquals(listOf("rabbit" to 3_000L), turn.spoken())
        // Drawing on closes the success bubble, and the robot never asks for help again.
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
        val right = result(listOf("rabbit"))
        val erased = rules.inkRemoved(drawn, strokeCount = 0, now = 3_100)
        val redrawn = erased.drawn(3_200)
        val next = rules.setRunning(rules.start(RABBIT, roundId = 2), isRunning = true, now = 3_100).drawn(3_200)
        val paused = rules.setRunning(drawn, isRunning = false, now = 3_100)
        for (turn in listOf(erased, redrawn, next, paused)) {
            assertEquals(turn, turn.answered(question, right, 4_000))
        }
        // The same answer counts for the drawing it was given for.
        assertTrue(drawn.answered(question, right, 4_000).attempt.isGuessed)
    }

    @Test
    fun unfinishedSuccessContinues() {
        val strokes = listOf(line(1f), line(2f), line(3f))
        val turn = running(unfinished = UnfinishedDrawing("rabbit", strokes, guessedStrokes = 2))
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

    // Ticks as often as the real clock, so the sun moves as on the paper.
    private fun CampaignTurn.ticked(from: Long, to: Long): CampaignTurn =
        (from..to step 50).fold(this) { turn, now -> rules.tick(turn, now) }

    @Test
    fun sunWaitsForTheFirstLine() {
        val blank = running().ticked(from = 0, to = 10_000)
        assertEquals(0, blank.daylightUsedMs)
        val drawing = blank.drawn(10_000).ticked(from = 10_050, to = 14_000)
        assertEquals(4_000, drawing.daylightUsedMs)
        // The help and the example cost no daylight either.
        val helped = drawing.withHelp(isShown = true).ticked(from = 14_050, to = 20_000)
        assertEquals(4_000, helped.daylightUsedMs)
        val paused = rules.setRunning(helped.withHelp(isShown = false), isRunning = false, now = 20_000)
        val back = rules.setRunning(paused.ticked(from = 20_050, to = 50_000), isRunning = true, now = 50_000)
        assertEquals(5_000, back.ticked(from = 50_050, to = 51_000).daylightUsedMs)
    }

    @Test
    fun screensSeeWholeSeconds() {
        val turn = running().drawn(0).ticked(from = 50, to = 1_950)
        assertEquals(1_950, turn.daylightUsedMs)
        assertEquals(1_000, turn.attempt.daylightUsedMs)
    }

    @Test
    fun starsForLightAndFewGuesses() {
        assertEquals(3, rules.tick(running().drawn(0).analyzed(100, "rabbit"), 3_000).attempt.stars)
        var turn = running().drawn(0).analyzed(100, "dog", "bird", "fish", "ant", "rabbit")
        for (now in 3_000L..15_000L step 3_000) turn = rules.tick(turn, now)
        assertEquals(3, turn.attempt.stars)
        turn = running().drawn(0).analyzed(100, "dog", "bird", "fish", "ant", "owl", "rabbit")
        for (now in 3_000L..15_000L step 3_000) turn = rules.tick(turn, now)
        // The sixth guess is one too many, which the paper already shows.
        assertEquals(2, turn.attempt.starsInReach)
        turn = rules.tick(turn, 18_000)
        assertTrue(turn.attempt.isGuessed)
        assertEquals(2, turn.attempt.stars)
        assertEquals(2, turn.attempt.starsInReach)
    }

    @Test
    fun sunsetLeavesOneStar() {
        val start = rules.start(RABBIT, roundId = 1, daylightUsedMs = DAY_MS - 1_000)
        val evening = rules.setRunning(start, isRunning = true, now = 0).drawn(0)
        assertEquals(3, evening.attempt.starsInReach)
        val night = rules.tick(evening, 1_000)
        assertTrue(night.attempt.isLate)
        assertTrue(night.attempt.hasSunJustSet)
        assertEquals(DAY_MS, night.daylightUsedMs)
        assertEquals(1, night.attempt.starsInReach)
        // The paper stays open, and the robot goes on guessing.
        assertTrue(night.attempt.isPaperOpen)
        assertEquals(1, rules.tick(night.analyzed(1_100, "rabbit"), 3_000).attempt.stars)
    }

    @Test
    fun nextMorningBringsNoLostStars() {
        val sketch = listOf(line())
        val late = running(unfinished = UnfinishedDrawing("rabbit", sketch, isLate = true))
        assertEquals(1, late.attempt.starsInReach)
        assertFalse(late.attempt.hasSunJustSet)
        val said = List(GUESSES_FOR_ALL_STARS) { GuessAttempt("label $it", .1f, 3_000) }
        val known = running(unfinished = UnfinishedDrawing("rabbit", sketch, guesses = said))
        assertEquals(2, known.attempt.starsInReach)
        // Blank paper in the new day is a new drawing.
        for (turn in listOf(late, known)) {
            assertEquals(3, rules.inkRemoved(turn, strokeCount = 0, now = 100).attempt.starsInReach)
        }
        val drawing = UnfinishedDrawing("rabbit", sketch)
        val night = rules.start(place = RABBIT, roundId = 1, unfinished = drawing, daylightUsedMs = DAY_MS)
        val blank = rules.inkRemoved(rules.setRunning(night, isRunning = true, now = 0), strokeCount = 0, now = 100)
        assertEquals(1, blank.attempt.starsInReach)
    }
}
