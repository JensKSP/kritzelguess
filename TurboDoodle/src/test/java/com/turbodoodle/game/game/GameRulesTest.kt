/*
 * Copyright (c) 2026 Jens Köhler <jens+turbodoodle@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package com.turbodoodle.game.game

import com.turbodoodle.game.ml.Prediction
import org.junit.Assert.*
import org.junit.Test

class GameRulesTest {
    @Test
    fun wrongGuessPenaltyBoundariesAndOverflow() {
        val calc = ScoreCalculator()
        listOf(
                0 to 1000,
                1 to 950,
                2 to 900,
                19 to 50,
                20 to 0,
                99999 to 0,
                -100 to 1000,
                Int.MAX_VALUE to 0,
            )
            .forEach { (guesses, score) ->
                assertEquals(score, calc.calculate(guesses))
            }
    }

    @Test
    fun recognitionRequiresValidRankOneRegardlessOfConfidence() {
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
    fun recognitionIgnoresCaseAndLabelPunctuation() {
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
                { GameConfig(threshold = Float.NaN) },
                { GameConfig(sampleIntervalMs = 0) },
                { GameConfig(brushWidth = -1f) },
                { GameConfig(roundDurationMs = 0) },
                { GameConfig(wrongGuessPenalty = 0) },
                { GameConfig(maximumScore = 49, wrongGuessPenalty = 50) },
            )
            .forEach {
                assertThrows(IllegalArgumentException::class.java) { it() }
            }
    }
}
