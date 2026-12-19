/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.game

import de.koehlerspeyer.games.kritzelguess.ml.Prediction
import kotlin.math.roundToInt

private const val MINIMUM_SAMPLE_INTERVAL_MS = 100
internal const val MIN_ROUND_DURATION_MS = 30_000L
internal const val MAX_ROUND_DURATION_MS = 120_000L

internal enum class InferenceMode {
    AUTO,
    MOCK,
    REAL,
}

internal data class GameConfig(
    val rounds: Int = 3,
    /**
     * The smallest share of the model's relative confidence that counts as a match. Weaker answers are never guessed,
     * so the game waits for new ink instead of working through the whole catalog. See the model contract for the data.
     */
    val minimumGuessConfidence: Float = 0.02f,
    val sampleIntervalMs: Long = 150,
    val brushWidth: Float = 24f,
    val firstGuessDelayMs: Long = 5000,
    val guessIntervalMs: Long = 3000,
    val roundDurationMs: Long = 30_000,
    val maximumScore: Int = 1000,
    val targetAllowlist: Set<String>? = null,
    val inferenceMode: InferenceMode = InferenceMode.AUTO,
    val initialDefaults: PlayDefaults? = null,
) {
    init {
        require(firstGuessDelayMs >= 0 && guessIntervalMs > 0)
        require(roundDurationMs in MIN_ROUND_DURATION_MS..MAX_ROUND_DURATION_MS && maximumScore > 0)
        require(rounds > 0 && minimumGuessConfidence.isFinite() && minimumGuessConfidence in 0f..1f)
        require(sampleIntervalMs >= MINIMUM_SAMPLE_INTERVAL_MS && brushWidth.isFinite() && brushWidth > 0)
    }
}

internal fun interface MonotonicClock {
    fun nowMs(): Long
}

/** Longer budgets reduce the starting score; active drawing time reduces it linearly to zero. */
internal class ScoreCalculator(
    private val basePoints: Int,
    private val standardDurationMs: Long,
    private val roundDurationMs: Long,
) {
    init {
        require(basePoints > 0 && standardDurationMs > 0 && roundDurationMs > 0)
    }

    fun calculate(elapsedMs: Long): Int {
        val timeFactor = (standardDurationMs.toDouble() / roundDurationMs).coerceAtMost(1.0)
        val remainingFraction =
            (roundDurationMs - elapsedMs.coerceIn(minimumValue = 0, maximumValue = roundDurationMs)).toDouble() /
                roundDurationMs
        return (basePoints * timeFactor * remainingFraction).roundToInt()
    }
}

/** A committed guess is correct by its label. Answers too weak to guess never reach this check. */
internal class RecognitionPolicy {
    fun recognizes(target: String, predictions: List<Prediction>): Boolean {
        val top = predictions.firstOrNull() ?: return false
        return predictions.all { it.confidence.isFinite() && it.confidence in 0f..1f } &&
            LabelComparator.equivalent(first = target, second = top.label) &&
            predictions.none { it.confidence > top.confidence }
    }
}
