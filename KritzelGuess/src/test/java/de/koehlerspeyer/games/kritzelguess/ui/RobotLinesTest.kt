/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui

import de.koehlerspeyer.games.kritzelguess.R
import de.koehlerspeyer.games.kritzelguess.game.GameState
import de.koehlerspeyer.games.kritzelguess.game.GuessAttempt
import de.koehlerspeyer.games.kritzelguess.game.RoundOutcome
import de.koehlerspeyer.games.kritzelguess.game.RoundResult
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RobotLinesTest {
    private fun guesses(count: Int, confidence: Float = .2f) =
        List(count) { GuessAttempt(label = "cat", confidence = confidence, elapsedMilliseconds = it * 3_000L) }

    private fun result(outcome: RoundOutcome, target: String = "cat", elapsedMs: Long = 20_000, guessCount: Int = 0) =
        RoundResult(
            target = target,
            elapsedMilliseconds = elapsedMs,
            points = 0,
            outcome = outcome,
            guessHistory = guesses(guessCount),
        )

    @Test
    fun guessMoodFollowsConfidence() {
        assertEquals(RobotMood.UNSURE, wrongGuessMood(emptyList()))
        assertEquals(RobotMood.UNSURE, wrongGuessMood(guesses(1)))
        assertEquals(RobotMood.UNSURE, wrongGuessMood(guesses(4)))
        assertEquals(RobotMood.MANY_GUESSES_WRONG, wrongGuessMood(guesses(5)))
        assertEquals(RobotMood.SURE, wrongGuessMood(guesses(1, confidence = .9f)))
        assertEquals(RobotMood.SURE, wrongGuessMood(guesses(8, confidence = .9f)))
    }

    @Test
    fun resultMoodFollowsOutcome() {
        assertEquals(RobotMood.TIMED_OUT, resultMood(result(RoundOutcome.TIMED_OUT)))
        assertEquals(RobotMood.SKIPPED, resultMood(result(RoundOutcome.SKIPPED)))
        assertEquals(RobotMood.WRITING, resultMood(result(RoundOutcome.WRITING_DETECTED)))
        val recognized = result(RoundOutcome.RECOGNIZED)
        val secondCheckMs = recognized.model.defaultFirstGuessDelayMs + recognized.model.defaultGuessIntervalMs
        fun moodAt(elapsedMs: Long) = resultMood(recognized.copy(elapsedMilliseconds = elapsedMs))
        assertEquals(RobotMood.RECOGNIZED_FAST, moodAt(secondCheckMs - 1))
        assertEquals(RobotMood.RECOGNIZED, moodAt(secondCheckMs))
        assertEquals(RobotMood.RECOGNIZED, moodAt(recognized.timeLimitMs - 3_001))
        assertEquals(RobotMood.RECOGNIZED_LATE, moodAt(recognized.timeLimitMs - 3_000))
    }

    // Even the fastest automatic next round leaves time to see the drawing without the robot's banner on it.
    @Test
    fun cheerEndsBeforeNextRound() {
        val fastestMs = AUTO_ADVANCE_DELAYS.filter { it > 0 }.min() * 1_000L
        assertTrue(fastestMs - CHEER_MS >= 500)
    }

    @Test
    fun sausagesShockAfterNoon() {
        val sausages = result(RoundOutcome.RECOGNIZED, target = "white_sausages_in_tureen")
        assertNull(wordLine(sausages, hour = 11))
        assertEquals(R.string.robot_word_white_sausages, wordLine(sausages, hour = 12))
        assertEquals(R.string.robot_word_white_sausages, wordLine(sausages, hour = 23))
    }

    @Test
    fun lettersGetNoWordRemark() {
        assertEquals(R.string.robot_word_robot, wordLine(result(RoundOutcome.TIMED_OUT, target = "robot"), hour = 9))
        assertNull(wordLine(result(RoundOutcome.WRITING_DETECTED, target = "robot"), hour = 9))
        assertNull(wordLine(result(RoundOutcome.RECOGNIZED), hour = 9))
    }

    @Test
    fun wordRemarksMatchTheCatalog() {
        val ids = File("src/main/assets/ml/ids.txt").readLines()
        assertEquals(emptySet<String>(), WORD_LINES.keys - ids.toSet())
    }

    @Test
    fun linesNeverRepeatInARow() {
        val lines = listOf("a", "b")
        (-3L..5L).forEach { turn -> assertNotEquals(lines.lineFor(turn), lines.lineFor(turn + 1)) }
        // A finished round keeps its guesses, so the next round's first remark follows on from the last one.
        val drawing = GameState(guessHistory = guesses(4))
        val next =
            GameState(guessHistory = guesses(1), roundResults = listOf(result(RoundOutcome.SKIPPED, guessCount = 4)))
        assertTrue(next.guessTurn == drawing.guessTurn + 1)
    }
}
