/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.data

import de.koehlerspeyer.games.kritzelguess.game.GameState
import de.koehlerspeyer.games.kritzelguess.game.RoundOutcome
import de.koehlerspeyer.games.kritzelguess.game.RoundResult
import de.koehlerspeyer.games.kritzelguess.game.ScoreCalculator
import de.koehlerspeyer.games.kritzelguess.ml.DoodleModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HighScoreTableTest {
    private val starterNames = List(10) { "Starter $it" }
    private val defaults = HighScoreTable.starterEntries(starterNames)

    @Test
    fun starterScoresAttainable() {
        assertEquals(starterNames, defaults.map { it.name })
        assertEquals(10, defaults.size)
        assertEquals(defaults.sortedByDescending { it.score }, defaults)
        defaults.forEachIndexed { index, entry ->
            val model =
                when (index) {
                    0 -> DoodleModel.QUICK_DRAW_345
                    1 -> DoodleModel.QUICK_DRAW_200
                    else -> DoodleModel.QUICK_DRAW_100
                }
            val bestRound =
                ScoreCalculator(model.maximumScore, model.defaultRoundDurationMs, model.defaultRoundDurationMs)
                    .calculate(model.defaultFirstGuessDelayMs)
            assertTrue(entry.score in 1 until bestRound * 3)
            assertTrue(entry.details.endsWith("${entry.score} game pts"))
        }
    }

    @Test
    fun insertsInOrderAndKeepsTen() {
        val updated = HighScoreTable.insert(entries = defaults, name = "New Player", score = 2500, details = "Easy")
        assertEquals(10, updated.size)
        assertEquals("New Player", updated[2].name)
        assertEquals(2500, updated[2].score)
        assertFalse(updated.any { it.score == 300 })
    }

    @Test
    fun trimsNameToSixteenCharacters() {
        val updated = HighScoreTable.insert(emptyList(), "  Sixteen letters!! extra", 42)
        assertEquals(16, updated.single().name.length)
        assertEquals("Sixteen letters!", updated.single().name)
    }

    @Test
    fun tenthPlaceQualification() {
        assertTrue(HighScoreTable.qualifies(defaults, 300))
        assertFalse(HighScoreTable.qualifies(defaults, 299))
    }

    @Test
    fun refreshOnlyUntouchedStarters() {
        val previousScores = listOf(4300, 3500, 2700, 2400, 2100, 1800, 1500, 1200, 900, 600)
        val previous =
            defaults.zip(previousScores) { entry, score ->
                entry.copy(
                    score = score,
                    details =
                        entry.details
                            .replace(oldValue = "Difficult · 30 s", newValue = "Difficult · 60 s")
                            .replace(oldValue = "Easy · 60 s", newValue = "Easy · 30 s")
                            .replace(oldValue = "${entry.score} game pts", newValue = "$score game pts"),
                )
            }
        assertEquals(defaults, HighScoreTable.refreshStarters(previous, starterNames))
        assertEquals(defaults, HighScoreTable.refreshStarters(defaults, starterNames))

        // A player can use a preset name; the full table must match before it is replaced.
        val played =
            HighScoreTable.insert(entries = previous, name = starterNames[0], score = 5000, details = "Difficult")
        assertEquals(played, HighScoreTable.refreshStarters(played, starterNames))
        val partial = previous.dropLast(1)
        assertEquals(partial, HighScoreTable.refreshStarters(partial, starterNames))
        assertTrue(HighScoreTable.refreshStarters(emptyList(), starterNames).isEmpty())
    }

    @Test
    fun earnedScoreSavedUnchanged() {
        val rounds =
            listOf(
                RoundResult(
                    target = "cat",
                    elapsedMilliseconds = 10_000,
                    points = 417,
                    outcome = RoundOutcome.RECOGNIZED,
                    model = DoodleModel.QUICK_DRAW_100,
                    timeLimitMs = 60_000,
                ),
                RoundResult(
                    target = "dog",
                    elapsedMilliseconds = 20_000,
                    points = 583,
                    outcome = RoundOutcome.RECOGNIZED,
                    model = DoodleModel.QUICK_DRAW_200,
                    timeLimitMs = 90_000,
                ),
                RoundResult(
                    target = "fish",
                    elapsedMilliseconds = 120_000,
                    points = 0,
                    outcome = RoundOutcome.TIMED_OUT,
                    model = DoodleModel.QUICK_DRAW_345,
                    timeLimitMs = 120_000,
                ),
            )
        val state = GameState(players = listOf("Ada"), roundResults = rounds)
        assertEquals(1000, HighScoreTable.completedPlayerEntries(state).single().score)
        assertEquals(state.currentPlayerScore, HighScoreTable.completedPlayerEntries(state).single().score)
        assertEquals(
            417,
            HighScoreTable.completedPlayerEntries(state.copy(totalRounds = 1, roundResults = rounds.take(1)))
                .single()
                .score,
        )
        assertTrue(HighScoreTable.completedPlayerEntries(state.copy(roundResults = rounds.take(2))).isEmpty())
    }
}
