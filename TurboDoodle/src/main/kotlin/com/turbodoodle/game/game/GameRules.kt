/*
 * Copyright (c) 2026 Jens Köhler <jens+turbodoodle@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package com.turbodoodle.game.game

import com.turbodoodle.game.ml.Prediction

private const val MINIMUM_SAMPLE_INTERVAL_MS = 100

enum class InferenceMode {
    AUTO,
    MOCK,
    REAL,
}

data class GameConfig(
    val rounds: Int = 3,
    val threshold: Float = 0.80f,
    val largeCatalogueThreshold: Float = 0.25f,
    val sampleIntervalMs: Long = 150,
    val brushWidth: Float = 24f,
    val firstGuessDelayMs: Long = 5000,
    val guessIntervalMs: Long = 3000,
    val roundDurationMs: Long = 60000,
    val maximumScore: Int = 1000,
    val wrongGuessPenalty: Int = 50,
    val targetAllowlist: Set<String>? = null,
    val inferenceMode: InferenceMode = InferenceMode.AUTO,
) {
    init {
        require(firstGuessDelayMs >= 0 && guessIntervalMs > 0)
        require(roundDurationMs in 30000..120000 && maximumScore > 0)
        require(wrongGuessPenalty in 1..maximumScore)
        require(rounds > 0 && threshold.isFinite() && threshold in 0f..1f)
        require(largeCatalogueThreshold.isFinite() && largeCatalogueThreshold in 0f..1f)
        require(sampleIntervalMs >= MINIMUM_SAMPLE_INTERVAL_MS && brushWidth.isFinite() && brushWidth > 0)
    }
}

fun interface MonotonicClock {
    fun nowMs(): Long
}

/** Points remain steady while drawing and fall only when a committed guess is wrong. */
class ScoreCalculator(private val maximumScore: Int = 1000, private val wrongGuessPenalty: Int = 50) {
    init {
        require(maximumScore > 0 && wrongGuessPenalty in 1..maximumScore)
    }

    fun calculate(wrongGuesses: Int): Int =
        (maximumScore.toLong() - wrongGuesses.coerceAtLeast(0).toLong() * wrongGuessPenalty).coerceAtLeast(0).toInt()
}

/** A committed guess is correct by its label, regardless of model confidence. */
class RecognitionPolicy {
    fun recognizes(target: String, predictions: List<Prediction>): Boolean {
        if (predictions.any { !it.confidence.isFinite() || it.confidence !in 0f..1f }) return false
        val top = predictions.firstOrNull() ?: return false
        return LabelComparator.equivalent(target, top.label) && predictions.none { it.confidence > top.confidence }
    }
}
