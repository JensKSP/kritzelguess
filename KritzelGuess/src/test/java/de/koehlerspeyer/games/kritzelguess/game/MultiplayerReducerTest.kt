/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.game

import de.koehlerspeyer.games.kritzelguess.data.HighScoreTable
import de.koehlerspeyer.games.kritzelguess.ml.Prediction
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class MultiplayerReducerTest {
    private val reducer = GameReducer(GameConfig(firstGuessDelayMs = 0, roundDurationMs = 60_000))

    @Test
    fun orderedPlayerTurns() {
        for (count in 1..MAX_PLAYERS) {
            val players = List(count) { "Player $it" }
            var state =
                reducer.startGame(
                    GameState(isPaused = false, players = players),
                    "cat",
                    timing = reducer.defaultTiming.copy(durationMs = 30_000),
                )
            repeat(3 * count) { turn ->
                assertEquals(turn % count, state.currentPlayerIndex)
                assertEquals(turn / count + 1, state.currentRound)
                assertEquals(GamePhase.WaitingToDraw, state.phase)
                state = reducer.drawingChanged(reducer.startRound(state, 0), 0)
                state =
                    if (state.currentPlayerIndex == 0) {
                        reducer.analysis(
                            state = state,
                            token = state.token,
                            predictions = listOf(Prediction("cat", 1f)),
                            writingDetected = false,
                            now = 1,
                        )
                    } else {
                        reducer.skip(state, 1)
                    }
                assertEquals(turn % count, state.roundResults.last().playerIndex)
                assertEquals(turn == 3 * count - 1, state.areAllTurnsFinished)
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
    fun turnEndsIndependently() {
        val waiting = reducer.startGame(GameState(isPaused = false, players = listOf("Ada", "Ben")), "cat")
        val drawing = reducer.drawingChanged(reducer.startRound(waiting, 0), 0)
        val ended =
            listOf(
                reducer.tick(drawing, 60_000),
                reducer.skip(drawing, 60_000),
                reducer.analysis(
                    state = drawing,
                    token = drawing.token,
                    predictions = listOf(Prediction("cat", 1f)),
                    writingDetected = true,
                    now = 60_000,
                ),
            )
        ended.forEach { state ->
            assertEquals(GamePhase.TurnFailed, state.phase)
            assertEquals(RoundOutcome.TIMED_OUT, state.roundResults.single().outcome)
            assertEquals(0, state.totalScore)
            assertSame(state, reducer.skip(state, 61_000))
            assertSame(state, reducer.tick(state, 61_000))
            val next = reducer.nextRound(state, "dog")
            assertEquals(1, next.currentPlayerIndex)
            assertEquals(1, next.currentRound)
            assertFalse(next.isTimedOut)
            assertNull(next.startedAtMillis)
            assertEquals(60_000L, next.roundTimeLeftMs)
            assertEquals(GamePhase.WaitingToDraw, reducer.tick(next, 90_000).phase)
            assertFalse(RoundTransitions.accepts(reducer.startRound(next, 90_000), drawing.token))
        }
    }

    @Test
    fun writingAllowsNextPlayer() {
        val waiting = reducer.startGame(GameState(isPaused = false, players = listOf("Ada", "Ben")), "cat")
        val drawing = reducer.drawingChanged(reducer.startRound(waiting, 0), 0)
        val ended =
            reducer.analysis(
                state = drawing,
                token = drawing.token,
                predictions = listOf(Prediction("dog", 1f)),
                writingDetected = true,
                now = 0,
            )
        assertEquals(RoundOutcome.WRITING_DETECTED, ended.roundResults.single().outcome)
        assertEquals(0, ended.totalScore)
        assertEquals(1, reducer.nextRound(ended, "dog").currentPlayerIndex)
    }

    @Test
    fun duplicateNamesKeepScores() {
        val state =
            GameState(
                players = listOf("Sam", "Sam"),
                totalRounds = 1,
                roundResults =
                    listOf(
                        RoundResult(
                            target = "cat",
                            elapsedMilliseconds = 1000,
                            points = 900,
                            outcome = RoundOutcome.RECOGNIZED,
                            playerIndex = 0,
                        ),
                    ),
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
