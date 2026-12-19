/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.game

import de.koehlerspeyer.games.kritzelguess.ml.Prediction
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class GameRulesTest {
    @Test
    fun timeControlsStartingScore() {
        val standard = ScoreCalculator(1000, 30_000, 30_000)
        assertEquals(1000, standard.calculate(0))
        assertEquals(667, standard.calculate(10_000))
        assertEquals(500, standard.calculate(15_000))
        assertEquals(0, standard.calculate(30_000))
        val doubleTime = ScoreCalculator(basePoints = 1000, standardDurationMs = 30_000, roundDurationMs = 60_000)
        assertEquals(500, doubleTime.calculate(0))
        assertEquals(417, doubleTime.calculate(10_000))
        assertEquals(250, doubleTime.calculate(30_000))
        assertEquals(0, doubleTime.calculate(60_000))
        assertEquals(
            333,
            ScoreCalculator(basePoints = 1000, standardDurationMs = 30_000, roundDurationMs = 90_000).calculate(0),
        )
        assertEquals(
            296,
            ScoreCalculator(basePoints = 1000, standardDurationMs = 30_000, roundDurationMs = 90_000).calculate(10_000),
        )
        assertEquals(
            1500,
            ScoreCalculator(basePoints = 1500, standardDurationMs = 45_000, roundDurationMs = 30_000).calculate(0),
        )
        assertEquals(
            750,
            ScoreCalculator(basePoints = 1500, standardDurationMs = 45_000, roundDurationMs = 30_000).calculate(15_000),
        )
        assertEquals(1000, ScoreCalculator(2000, 60_000, 60_000).calculate(30_000))
    }

    @Test
    fun scoresBoundedAndMonotonic() {
        val calc = ScoreCalculator(basePoints = 1000, standardDurationMs = 30_000, roundDurationMs = 90_000)
        assertEquals(333, calc.calculate(Long.MIN_VALUE))
        assertEquals(0, calc.calculate(Long.MAX_VALUE))
        assertEquals(167, calc.calculate(45_000))
        // Rounding the starting points first would yield 166 here instead of 167.
        assertEquals(167, calc.calculate(45_020))
        var previous = calc.calculate(0)
        for (elapsed in 0L..90_000L step 137) {
            val score = calc.calculate(elapsed)
            assertTrue(score in 0..previous)
            previous = score
        }
        assertThrows(IllegalArgumentException::class.java) { ScoreCalculator(0, 30_000, 30_000) }
        assertThrows(IllegalArgumentException::class.java) {
            ScoreCalculator(basePoints = 1000, standardDurationMs = 0, roundDurationMs = 30_000)
        }
        assertThrows(IllegalArgumentException::class.java) {
            ScoreCalculator(basePoints = 1000, standardDurationMs = 30_000, roundDurationMs = 0)
        }
    }

    @Test
    fun onlyRankOneCanWin() {
        val policy = RecognitionPolicy()
        assertTrue(policy.recognizes("cat", listOf(Prediction("cat", .70f))))
        listOf(0f, .18f, .69f, 1f).forEach {
            assertTrue(policy.recognizes("Face", listOf(Prediction("face", it))))
        }
        listOf(
                emptyList(),
                listOf(Prediction("fish", .9f)),
                listOf(Prediction("cat", Float.NaN)),
                listOf(Prediction("cat", Float.POSITIVE_INFINITY)),
                listOf(Prediction("cat", 1.1f)),
                listOf(Prediction("cat", -.1f)),
                listOf(Prediction("cat", .7f), Prediction("fish", .8f)),
            )
            .forEach {
                assertFalse(policy.recognizes("cat", it))
            }
    }

    @Test
    fun labelsIgnorePresentation() {
        val policy = RecognitionPolicy()
        listOf("Hot Dog", "hot-dog", "HOT_DOG", "hot.dog", "Höt-Dög").forEach {
            assertTrue(policy.recognizes("hot dog", listOf(Prediction(it, .8f))))
        }
        assertTrue(policy.recognizes("STRASSE", listOf(Prediction("Straße", .8f))))
        assertTrue(policy.recognizes("coeur", listOf(Prediction("cœur", .8f))))
        assertTrue(policy.recognizes("Face", listOf(Prediction("face", .8f))))
        assertTrue(policy.recognizes("Sunglasses", listOf(Prediction("Sun-Glasses", .8f))))
        assertFalse(policy.recognizes("hot dog", listOf(Prediction("hot dog stand", .8f))))
        assertFalse(policy.recognizes("---", listOf(Prediction("_", .8f))))
    }

    @Test
    fun configRejectsInvalidValues() {
        listOf<() -> Unit>(
                { GameConfig(rounds = 0) },
                { GameConfig(minimumGuessConfidence = Float.NaN) },
                { GameConfig(minimumGuessConfidence = 1.1f) },
                { GameConfig(sampleIntervalMs = 0) },
                { GameConfig(brushWidth = -1f) },
                { GameConfig(roundDurationMs = 0) },
                { GameConfig(maximumScore = 0) },
            )
            .forEach {
                assertThrows(IllegalArgumentException::class.java) { it() }
            }
    }
}
