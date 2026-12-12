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
import de.koehlerspeyer.games.kritzelguess.ml.DrawingDifficulty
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
                    0 -> DrawingDifficulty.HARD
                    1 -> DrawingDifficulty.MEDIUM
                    else -> DrawingDifficulty.EASY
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
    fun keepsWholeCharactersInNames() {
        // An emoji that crosses the 16th UTF-16 unit is left out whole instead of by half.
        val name = "abcdefghijklmn\uD83D\uDE00"
        assertEquals(name, HighScoreTable.insert(emptyList(), "$name extra", 42).single().name)
        assertEquals(
            "abcdefghijklmno",
            HighScoreTable.insert(emptyList(), "abcdefghijklmno\uD83D\uDE00", 42).single().name,
        )
    }

    @Test
    fun tenthPlaceQualification() {
        assertTrue(HighScoreTable.qualifies(defaults, 301))
        assertFalse(HighScoreTable.qualifies(defaults, 300))
        // A tie with tenth place would not stay in the table.
        assertEquals(defaults, HighScoreTable.insert(entries = defaults, name = "New Player", score = 300))
    }

    @Test
    fun streakStartersPerLevel() {
        val tables = DrawingDifficulty.entries.map { HighScoreTable.streakStarterEntries(starterNames, it) }
        tables.forEach { starters ->
            assertEquals(10, starters.size)
            assertEquals(starterNames.toSet(), starters.map { it.name }.toSet())
            assertEquals(starters.sortedByDescending { it.score }, starters)
        }
        // A run has to beat tenth place: five in a row on Easy, four on Medium, three on Difficult.
        assertEquals(
            listOf(5, 4, 3),
            tables.map { starters -> (1..30).first { HighScoreTable.qualifies(starters, it) } },
        )
        assertEquals(listOf(20, 15, 10), tables.map { it.first().score })
        assertEquals(
            listOf("Easy · 60 s · 20 game pts", "Medium · 45 s · 15 game pts", "Difficult · 30 s · 10 game pts"),
            tables.map { it.first().details },
        )
        assertEquals(3, tables.map { it.first().name }.distinct().size)
    }

    @Test
    fun startersJoinEarnedStreaks() {
        val starters = HighScoreTable.streakStarterEntries(starterNames, DrawingDifficulty.HARD)
        val earned =
            listOf(HighScoreEntry("Ada", 12, "Difficult"), HighScoreEntry("Bo", 2, "Difficult")) +
                List(3) { HighScoreEntry("Tester", 0, "Difficult") }
        val merged = HighScoreTable.addStarters(earned, starters)
        assertEquals(listOf(12, 10, 8, 6, 5, 4, 4, 3, 3, 2), merged.map { it.score })
        assertEquals("Ada", merged.first().name)
        // An earned streak stays ahead of starters with the same length; empty runs drop out.
        assertEquals("Bo", merged.last().name)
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
                    model = DrawingDifficulty.EASY,
                    timeLimitMs = 60_000,
                ),
                RoundResult(
                    target = "dog",
                    elapsedMilliseconds = 20_000,
                    points = 583,
                    outcome = RoundOutcome.RECOGNIZED,
                    model = DrawingDifficulty.MEDIUM,
                    timeLimitMs = 90_000,
                ),
                RoundResult(
                    target = "fish",
                    elapsedMilliseconds = 120_000,
                    points = 0,
                    outcome = RoundOutcome.TIMED_OUT,
                    model = DrawingDifficulty.HARD,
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
