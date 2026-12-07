/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.game

import de.koehlerspeyer.games.kritzelguess.ml.DrawingDifficulty
import de.koehlerspeyer.games.kritzelguess.ml.Prediction
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class GameReducerTest {
    private val reducer = GameReducer(GameConfig(firstGuessDelayMs = 0, roundDurationMs = 60_000))
    private var time = 1000L
    private val clock = MonotonicClock { time }

    private fun waiting() =
        reducer.startGame(GameState(isPaused = false, selectedModel = DrawingDifficulty.EASY), "cat")

    private fun start() = reducer.startRound(waiting(), time)

    private fun draw(s: GameState) = reducer.drawingChanged(s, clock.nowMs())

    private fun win(s: GameState, token: AnalysisToken = s.token) =
        reducer.analysis(
            state = s,
            token = token,
            predictions = listOf(Prediction("cat", .85f)),
            writingDetected = false,
            now = clock.nowMs(),
        )

    @Test
    fun startRevealsAndStartsClock() {
        val waiting = waiting()
        time = 10_000
        assertEquals(0L, reducer.tick(waiting, time).elapsedMilliseconds)
        assertFalse(waiting.isDrawingEnabled)
        val started = reducer.startRound(waiting, time)
        assertEquals(GamePhase.Drawing, started.phase)
        assertTrue(started.isDrawingEnabled)
        assertEquals(0L, started.firstGuessAtMs)
        val first = draw(started)
        time += 1000
        val second = draw(first)
        assertEquals(1000L, second.elapsedMilliseconds)
        assertEquals(10_000L, second.startedAtMillis)
        assertEquals(983, win(second).totalScore)
    }

    @Test
    fun duplicateResultsAreHarmless() {
        val drawing = draw(start())
        time += 500
        val done = win(drawing)
        assertEquals(1, win(done, drawing.token).roundResults.size)
        val next = reducer.nextRound(done, "fish")
        assertSame(next, reducer.nextRound(next, "tree"))
        assertSame(next, win(next, drawing.token))
        assertEquals(2, next.currentRound)
    }

    @Test
    fun skipSummaryAndReplay() {
        var s = start()
        repeat(3) { round ->
            s = reducer.skip(s, time)
            assertEquals(round + 1, s.roundResults.size)
            assertSame(s, reducer.skip(s, time))
            s = reducer.nextRound(s, "cat")
            if (round < 2) s = reducer.startRound(s, time)
        }
        assertEquals(GamePhase.GameComplete, s.phase)
        assertNull(s.averageRecognitionMs)
        val replay = reducer.startGame(s, "fish")
        assertTrue(replay.sessionId > s.sessionId)
        assertTrue(replay.roundId > s.roundId)
        assertTrue(replay.roundResults.isEmpty())
        assertEquals(0, replay.totalScore)
        assertEquals(0L, replay.elapsedMilliseconds)
    }

    @Test
    fun editsInvalidateOldEpochs() {
        val first = draw(start())
        time += 100
        val continued = draw(first)
        assertTrue(RoundTransitions.accepts(continued, first.token))
        val edited = reducer.edit(continued, time)
        assertFalse(RoundTransitions.accepts(edited, first.token))
        assertEquals(100L, edited.elapsedMilliseconds)
        assertEquals(first.startedAtMillis, edited.startedAtMillis)
        assertTrue(edited.guesses.isEmpty())
    }

    @Test
    fun pausedResultsRejected() {
        val first = draw(start())
        time += 500
        val pausedState = reducer.pause(first, time)
        time += 5000
        assertSame(pausedState, win(pausedState, first.token))
        val resumed = reducer.resume(pausedState, time)
        assertFalse(RoundTransitions.accepts(resumed, first.token))
        time += 500
        assertEquals(1000L, reducer.tick(resumed, time).elapsedMilliseconds)
        val result = win(draw(resumed))
        assertEquals(983, result.totalScore)
    }

    @Test
    fun writingAndAverageScore() {
        val drawing = draw(start())
        time += 200
        val cheating =
            reducer.analysis(
                state = drawing,
                token = drawing.token,
                predictions = listOf(Prediction("cat", .99f)),
                writingDetected = true,
                now = time,
            )
        assertEquals(GamePhase.CheatingDetected, cheating.phase)
        assertEquals(0, cheating.totalScore)
        val waiting = reducer.nextRound(cheating, "cat")
        val next = draw(reducer.startRound(waiting, time))
        time += 1000
        val won = win(next)
        assertEquals(1000L, won.averageRecognitionMs)
        assertEquals(won.roundResults.sumOf { it.points }, won.totalScore)
        val home = reducer.endGame(won)
        assertSame(home, win(home, next.token))
    }
}
