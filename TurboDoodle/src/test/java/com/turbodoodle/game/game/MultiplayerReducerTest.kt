/*
 * Copyright (c) 2026 Jens Köhler <jens+turbodoodle@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package com.turbodoodle.game.game

import com.turbodoodle.game.data.HighScoreTable
import com.turbodoodle.game.ml.Prediction
import org.junit.Assert.*
import org.junit.Test

class MultiplayerReducerTest {
    private val reducer = GameReducer(GameConfig(firstGuessDelayMs = 0))

    @Test
    fun everyPlayerGetsThreeTurnsInOrderWithSeparateScores() {
        for (count in 1..MAX_PLAYERS) {
            val players = List(count) { "Player $it" }
            var state = reducer.startGame(GameState(paused = false, players = players), "cat", roundDurationMs = 30000)
            repeat(3 * count) { turn ->
                assertEquals(turn % count, state.currentPlayerIndex)
                assertEquals(turn / count + 1, state.currentRound)
                assertEquals(GamePhase.WaitingToDraw, state.phase)
                state = reducer.drawingChanged(reducer.startRound(state, 0), 0)
                state =
                    if (state.currentPlayerIndex == 0) {
                        reducer.analysis(state, state.token, listOf(Prediction("cat", 1f)), false, 1)
                    } else reducer.skip(state, 1)
                assertEquals(turn % count, state.roundResults.last().playerIndex)
                assertEquals(turn == 3 * count - 1, state.allTurnsFinished)
                state = reducer.nextRound(state, "cat")
            }
            assertEquals(GamePhase.GameComplete, state.phase)
            assertEquals(3000, state.totalScore)
            state.players.indices.forEach { index ->
                assertEquals(3, state.resultsForPlayer(index).size)
                assertEquals(if (index == 0) 3000 else 0, state.resultsForPlayer(index).sumOf { it.points })
            }
            val entries = HighScoreTable.completedPlayerEntries(state)
            assertEquals(count, entries.size)
            assertEquals(3000, entries.first().score)
            assertTrue(entries.drop(1).all { it.score == 0 })
        }
    }

    @Test
    fun timeoutOrLateSkipOrInferenceEndsOnlyOneTurn() {
        val waiting = reducer.startGame(GameState(paused = false, players = listOf("Ada", "Ben")), "cat")
        val drawing = reducer.drawingChanged(reducer.startRound(waiting, 0), 0)
        val ended =
            listOf(
                reducer.tick(drawing, 60000),
                reducer.skip(drawing, 60000),
                reducer.analysis(drawing, drawing.token, listOf(Prediction("cat", 1f)), true, 60000),
            )
        ended.forEach { state ->
            assertEquals(GamePhase.TurnFailed, state.phase)
            assertEquals(RoundOutcome.TIMED_OUT, state.roundResults.single().outcome)
            assertEquals(0, state.totalScore)
            assertSame(state, reducer.skip(state, 61000))
            assertSame(state, reducer.tick(state, 61000))
            val next = reducer.nextRound(state, "dog")
            assertEquals(1, next.currentPlayerIndex)
            assertEquals(1, next.currentRound)
            assertFalse(next.timedOut)
            assertNull(next.startedAtMillis)
            assertEquals(60000L, next.roundTimeLeftMs)
            assertEquals(GamePhase.WaitingToDraw, reducer.tick(next, 90000).phase)
            assertFalse(reducer.accepts(reducer.startRound(next, 90000), drawing.token))
        }
    }

    @Test
    fun outOfPointsAndWritingDetectionStillAllowTheNextPlayer() {
        val expensive = GameReducer(GameConfig(firstGuessDelayMs = 0, wrongGuessPenalty = 1000))
        val waiting = expensive.startGame(GameState(paused = false, players = listOf("Ada", "Ben")), "cat")
        val drawing = expensive.drawingChanged(expensive.startRound(waiting, 0), 0)
        for (writing in listOf(false, true)) {
            val ended = expensive.analysis(drawing, drawing.token, listOf(Prediction("dog", 1f)), writing, 0)
            assertTrue(ended.terminal)
            assertEquals(
                if (writing) RoundOutcome.WRITING_DETECTED else RoundOutcome.OUT_OF_POINTS,
                ended.roundResults.single().outcome,
            )
            assertEquals(1, expensive.nextRound(ended, "dog").currentPlayerIndex)
        }
    }

    @Test
    fun duplicateNamesKeepDistinctScoresAndIncompletePlayersDoNotEnterLeaderboard() {
        val state =
            GameState(
                players = listOf("Sam", "Sam"),
                totalRounds = 1,
                roundResults = listOf(RoundResult("cat", 1000, 900, RoundOutcome.RECOGNIZED, playerIndex = 0)),
            )
        assertEquals(900, state.currentPlayerScore)
        assertEquals(0, state.copy(currentPlayerIndex = 1).currentPlayerScore)
        assertEquals(1, HighScoreTable.completedPlayerEntries(state).size)
        val home = reducer.endGame(state)
        val replay = reducer.startGame(home, "dog")
        assertEquals(state.players, replay.players)
        assertEquals(0, replay.currentPlayerIndex)
        assertEquals(1, replay.currentRound)
        assertTrue(replay.roundResults.isEmpty())
        assertEquals(1, PlayerSetup().count)
    }
}
