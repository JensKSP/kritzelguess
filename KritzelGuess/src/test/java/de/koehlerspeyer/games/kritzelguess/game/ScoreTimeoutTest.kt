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

class ScoreTimeoutTest {
    private val reducer = GameReducer(GameConfig(roundDurationMs = 60_000))

    private fun drawing(format: GameFormat = GameFormat.POINTS_CHALLENGE) =
        reducer.drawingChanged(
            reducer.startRound(
                reducer.startGame(
                    GameState(isPaused = false, format = format, selectedModel = DrawingDifficulty.EASY),
                    "cat",
                ),
                0,
            ),
            0,
        )

    private fun wrong(s: GameState, now: Long) =
        reducer.analysis(
            state = s,
            token = s.token,
            predictions = listOf(Prediction("fish", .9f)),
            writingDetected = false,
            now = now,
        )

    @Test
    fun streakEndsOnFirstMiss() {
        val drawing = drawing(GameFormat.ALL_YOU_CAN_DRAW)
        val missedGuess = wrong(drawing, 5000)
        assertEquals(GamePhase.Drawing, missedGuess.phase)
        val late = reducer.drawingChanged(missedGuess, 59_999)
        val recognized =
            reducer.analysis(
                state = late,
                token = late.token,
                predictions = listOf(Prediction("cat", 1f)),
                writingDetected = false,
                now = 59_999,
            )
        assertEquals(1, recognized.totalScore)
        assertFalse(recognized.areAllTurnsFinished)

        val failures =
            listOf(
                reducer.tick(drawing, 60_000),
                reducer.skip(drawing, 1),
                reducer.analysis(
                    state = drawing,
                    token = drawing.token,
                    predictions = emptyList(),
                    writingDetected = true,
                    now = 1,
                ),
            )
        failures.forEach { failed ->
            assertTrue(failed.areAllTurnsFinished)
            assertEquals(0, failed.totalScore)
            assertEquals(GamePhase.GameComplete, reducer.nextRound(failed, "dog").phase)
        }
    }

    @Test
    fun scoreDecreasesWithTime() {
        val pending = wrong(drawing(), 100)
        assertEquals(0L, pending.firstGuessAtMs)
        assertEquals(917, reducer.tick(pending, 4999).remainingScore)
        val first = reducer.tick(pending, 5000)
        assertEquals(0L, first.firstGuessAtMs)
        assertEquals(917, first.remainingScore)
        assertEquals(55_000L, first.roundTimeLeftMs)
        val halfway = reducer.tick(first, 30_000)
        assertEquals(500, halfway.remainingScore)
        assertEquals(30_000L, halfway.roundTimeLeftMs)
    }

    @Test
    fun timeoutRecordedOnce() {
        val first = wrong(drawing(), 5000)
        val almost = reducer.tick(first, 59_999)
        assertEquals(0, almost.remainingScore)
        assertEquals(GamePhase.Drawing, almost.phase)
        val over = reducer.tick(almost, 60_000)
        assertEquals(GamePhase.TurnFailed, over.phase)
        assertTrue(over.isTimedOut)
        assertEquals(0, over.remainingScore)
        assertEquals(RoundOutcome.TIMED_OUT, over.roundResults.single().outcome)
        assertEquals(0, over.roundResults.single().points)
        assertSame(over, reducer.tick(over, 100_000))
        assertSame(
            over,
            reducer.analysis(
                state = over,
                token = first.token,
                predictions = listOf(Prediction("cat", 1f)),
                writingDetected = false,
                now = 100_000,
            ),
        )
        assertSame(over, reducer.skip(over, 100_000))
    }

    @Test
    fun successBanksScore() {
        val first = wrong(drawing(), 5000)
        val newer = reducer.drawingChanged(first, 11_000)
        val success =
            reducer.analysis(
                state = newer,
                token = newer.token,
                predictions = listOf(Prediction("cat", 1f)),
                writingDetected = false,
                now = 11_000,
            )
        assertEquals(817, success.totalScore)
        val next = reducer.nextRound(success, "fish")
        assertEquals(1000, next.remainingScore)
        assertEquals(60_000L, next.roundTimeLeftMs)
        assertNull(next.firstGuessAtMs)
        assertEquals(817, next.totalScore)
    }

    @Test
    fun pausesFreezeScoreAndDeadline() {
        val first = wrong(drawing(), 5000)
        val pausedState = reducer.pause(first, 15_000)
        assertEquals(750, pausedState.remainingScore)
        assertSame(pausedState, reducer.tick(pausedState, 40_000))
        val resumed = reducer.resume(pausedState, 45_000)
        assertEquals(750, reducer.tick(resumed, 45_000).remainingScore)
        assertEquals(GamePhase.Drawing, reducer.tick(resumed, 89_999).phase)
        assertEquals(GamePhase.TurnFailed, reducer.tick(resumed, 90_000).phase)
    }

    @Test
    fun lateInferenceCannotWin() {
        val waiting =
            reducer.startGame(
                previous = GameState(isPaused = false, selectedModel = DrawingDifficulty.EASY),
                target = "cat",
                timing = reducer.defaultTiming.copy(firstDelayMs = 5000, intervalMs = 3000, durationMs = 30_000),
            )
        val custom = reducer.drawingChanged(reducer.startRound(waiting, 0), 0)
        val first = wrong(custom, 5000)
        val newer = reducer.drawingChanged(first, 29_900)
        val result =
            reducer.analysis(
                state = newer,
                token = newer.token,
                predictions = listOf(Prediction("cat", 1f)),
                writingDetected = false,
                now = 30_000,
            )
        assertTrue(result.isTimedOut)
        assertEquals(0, result.totalScore)
    }

    @Test
    fun skipAndReplayReset() {
        val first = wrong(drawing(), 5000)
        val skipped = reducer.skip(first, 6000)
        assertFalse(skipped.isTimedOut)
        assertEquals(0, skipped.totalScore)
        val over = reducer.tick(first, 60_000)
        val replay = reducer.startGame(over, "cat")
        assertFalse(replay.isTimedOut)
        assertEquals(1000, replay.remainingScore)
        assertNull(replay.firstGuessAtMs)
        assertTrue(replay.roundResults.isEmpty())
    }

    @Test
    fun soloTimeoutsAllowLeaderboard() {
        var state = drawing()
        repeat(3) { round ->
            val start = round * 70_000L
            state = reducer.tick(state, start + 60_000)
            assertEquals(GamePhase.TurnFailed, state.phase)
            assertEquals(round + 1, state.roundResults.size)
            assertEquals(0, state.roundResults.last().points)
            state = reducer.nextRound(state, "cat")
            if (round < 2) state = reducer.startRound(state, start + 70_000)
        }
        assertEquals(GamePhase.GameComplete, state.phase)
        assertEquals(0, state.totalScore)
        assertEquals(3, state.roundResults.size)
    }

    @Test
    fun guessesUseAcceptanceTime() {
        val reducer = GameReducer(GameConfig(firstGuessDelayMs = 0))
        var state =
            reducer.startGame(
                GameState(isPaused = false),
                "cat",
                timing = reducer.defaultTiming.copy(durationMs = 30_000),
            )
        state = reducer.drawingChanged(reducer.startRound(state, 0), 0)
        val before = reducer.tick(state, 10_000)
        val guessed =
            reducer.analysis(
                state = before,
                token = before.token,
                predictions = listOf(Prediction("fish", .9f)),
                writingDetected = false,
                now = 10_000,
            )
        assertEquals(667, before.remainingScore)
        assertEquals(before.remainingScore, guessed.remainingScore)
        assertEquals(GamePhase.Drawing, guessed.phase)
        val ink = reducer.drawingChanged(guessed, 15_000)
        val won =
            reducer.analysis(
                state = ink,
                token = ink.token,
                predictions = listOf(Prediction("cat", .9f)),
                writingDetected = false,
                now = 15_000,
            )
        assertEquals(500, won.remainingScore)
        assertEquals(500, won.totalScore)
        assertSame(won, reducer.tick(won, 25_000))
    }
}
