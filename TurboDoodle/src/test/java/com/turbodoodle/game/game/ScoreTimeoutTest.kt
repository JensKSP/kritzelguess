/*
 * Copyright (c) 2026 Jens Köhler <jens+turbodoodle@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package com.turbodoodle.game.game

import com.turbodoodle.game.ml.Prediction
import org.junit.Assert.*
import org.junit.Test

class ScoreTimeoutTest {
    private val reducer = GameReducer()

    private fun drawing() =
        reducer.drawingChanged(
            reducer.startRound(reducer.startGame(GameState(paused = false), "cat"), 0),
            0,
        )

    private fun wrong(s: GameState, now: Long) =
        reducer.analysis(s, s.token, listOf(Prediction("fish", .9f)), false, now)

    @Test
    fun scoreStaysStillWhileTimerCountsDownAndWrongGuessCostsFifty() {
        val pending = wrong(drawing(), 100)
        assertEquals(0L, pending.firstGuessAtMs)
        assertEquals(1000, reducer.tick(pending, 4999).remainingScore)
        val first = reducer.tick(pending, 5000)
        assertEquals(0L, first.firstGuessAtMs)
        assertEquals(950, first.remainingScore)
        assertEquals(55000L, first.roundTimeLeftMs)
        val halfway = reducer.tick(first, 30000)
        assertEquals(950, halfway.remainingScore)
        assertEquals(30000L, halfway.roundTimeLeftMs)
    }

    @Test
    fun zeroImmediatelyEndsSessionAndRecordsTimeoutExactlyOnce() {
        val first = wrong(drawing(), 5000)
        val almost = reducer.tick(first, 59999)
        assertEquals(950, almost.remainingScore)
        assertEquals(GamePhase.Drawing, almost.phase)
        val over = reducer.tick(almost, 60000)
        assertEquals(GamePhase.GameComplete, over.phase)
        assertTrue(over.timedOut)
        assertEquals(0, over.remainingScore)
        assertEquals(RoundOutcome.TIMED_OUT, over.roundResults.single().outcome)
        assertEquals(0, over.roundResults.single().points)
        assertSame(over, reducer.tick(over, 100000))
        assertSame(over, reducer.analysis(over, first.token, listOf(Prediction("cat", 1f)), false, 100000))
        assertSame(over, reducer.skip(over, 100000))
    }

    @Test
    fun successBanksRemainingScoreAndNextDrawingResetsBudget() {
        val first = wrong(drawing(), 5000)
        val newer = reducer.drawingChanged(first, 11000)
        val success = reducer.analysis(newer, newer.token, listOf(Prediction("cat", 1f)), false, 11000)
        assertEquals(950, success.totalScore)
        val next = reducer.nextRound(success, "fish")
        assertEquals(1000, next.remainingScore)
        assertEquals(60000L, next.roundTimeLeftMs)
        assertNull(next.firstGuessAtMs)
        assertEquals(950, next.totalScore)
    }

    @Test
    fun pausesFreezeScoreAndDeadline() {
        val first = wrong(drawing(), 5000)
        val paused = reducer.pause(reducer.tick(first, 15000), 15000)
        val resumed = reducer.resume(paused, 45000)
        assertEquals(950, reducer.tick(resumed, 45000).remainingScore)
        assertEquals(GamePhase.Drawing, reducer.tick(resumed, 89999).phase)
        assertEquals(GamePhase.GameComplete, reducer.tick(resumed, 90000).phase)
    }

    @Test
    fun configuredThirtySecondBudgetAndLateInferenceCannotBeatDeadline() {
        val waiting = reducer.startGame(GameState(paused = false), "cat", 5000, 3000, 30000)
        val custom = reducer.drawingChanged(reducer.startRound(waiting, 0), 0)
        val first = wrong(custom, 5000)
        val newer = reducer.drawingChanged(first, 29900)
        val result = reducer.analysis(newer, newer.token, listOf(Prediction("cat", 1f)), false, 30000)
        assertTrue(result.timedOut)
        assertEquals(0, result.totalScore)
    }

    @Test
    fun skipCostsNoExtraPenaltyAndReplayResetsTimeout() {
        val first = wrong(drawing(), 5000)
        val skipped = reducer.skip(first, 6000)
        assertFalse(skipped.timedOut)
        assertEquals(0, skipped.totalScore)
        val over = reducer.tick(first, 60000)
        val replay = reducer.startGame(over, "cat")
        assertFalse(replay.timedOut)
        assertEquals(1000, replay.remainingScore)
        assertNull(replay.firstGuessAtMs)
        assertTrue(replay.roundResults.isEmpty())
    }

    @Test
    fun aWrongGuessThatUsesTheLastPointsEndsTheGame() {
        val expensive = GameReducer(GameConfig(firstGuessDelayMs = 0, wrongGuessPenalty = 1000))
        val started =
            expensive.drawingChanged(
                expensive.startRound(expensive.startGame(GameState(paused = false), "cat"), 0),
                0,
            )
        val result = expensive.analysis(started, started.token, listOf(Prediction("fish", .9f)), false, 0)
        assertEquals(0, result.remainingScore)
        assertEquals(GamePhase.GameComplete, result.phase)
        assertEquals(RoundOutcome.OUT_OF_POINTS, result.roundResults.single().outcome)
        assertFalse(result.timedOut)
    }
}
