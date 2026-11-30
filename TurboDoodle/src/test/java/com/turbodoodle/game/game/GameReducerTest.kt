/*
 * Copyright (c) 2026 Jens Köhler <jens+turbodoodle@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package com.turbodoodle.game.game

import com.turbodoodle.game.ml.Prediction
import org.junit.Assert.*
import org.junit.Test

class GameReducerTest {
    private val reducer = GameReducer(GameConfig(firstGuessDelayMs = 0))
    private var time = 1000L
    private val clock = MonotonicClock { time }

    private fun waiting() = reducer.startGame(GameState(paused = false), "cat")

    private fun start() = reducer.startRound(waiting(), time)

    private fun draw(s: GameState) = reducer.drawingChanged(s, clock.nowMs())

    private fun win(s: GameState, token: AnalysisToken = s.token) =
        reducer.analysis(s, token, listOf(Prediction("cat", .85f)), false, clock.nowMs())

    @Test
    fun explicitStartRevealsRoundAndStartsClockBeforeFirstPoint() {
        val waiting = waiting()
        time = 10000
        assertEquals(0L, reducer.tick(waiting, time).elapsedMilliseconds)
        assertFalse(waiting.drawingEnabled)
        val started = reducer.startRound(waiting, time)
        assertEquals(GamePhase.Drawing, started.phase)
        assertTrue(started.drawingEnabled)
        assertEquals(0L, started.firstGuessAtMs)
        val first = draw(started)
        time += 1000
        val second = draw(first)
        assertEquals(1000L, second.elapsedMilliseconds)
        assertEquals(10000L, second.startedAtMillis)
        assertEquals(1000, win(second).totalScore)
    }

    @Test
    fun duplicateResultsAndRapidNextAreHarmless() {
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
    fun threeRoundsSkipSummaryAndReplay() {
        var s = start()
        repeat(3) {
            s = reducer.skip(s, time)
            assertEquals(it + 1, s.roundResults.size)
            assertSame(s, reducer.skip(s, time))
            s = reducer.nextRound(s, "cat")
            if (it < 2) s = reducer.startRound(s, time)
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
    fun editsPreserveTimeAndInvalidateOnlyDestructiveEpochs() {
        val first = draw(start())
        time += 100
        val continued = draw(first)
        assertTrue(reducer.accepts(continued, first.token))
        val edited = reducer.edit(continued, time)
        assertFalse(reducer.accepts(edited, first.token))
        assertEquals(100L, edited.elapsedMilliseconds)
        assertEquals(first.startedAtMillis, edited.startedAtMillis)
        assertTrue(edited.guesses.isEmpty())
    }

    @Test
    fun pausesExcludedAndOldResultsRejected() {
        val first = draw(start())
        time += 500
        val paused = reducer.pause(first, time)
        time += 5000
        assertSame(paused, win(paused, first.token))
        val resumed = reducer.resume(paused, time)
        assertFalse(reducer.accepts(resumed, first.token))
        time += 500
        assertEquals(1000L, reducer.tick(resumed, time).elapsedMilliseconds)
        val result = win(draw(resumed))
        assertEquals(1000, result.totalScore)
    }

    @Test
    fun writingWinsAndAverageExcludesFailures() {
        val drawing = draw(start())
        time += 200
        val cheating = reducer.analysis(drawing, drawing.token, listOf(Prediction("cat", .99f)), true, time)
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
