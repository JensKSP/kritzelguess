/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ml

import kotlin.math.abs
import kotlin.math.exp

private const val MAX_PIXEL_CHANNEL = 255

private val SUPPORTED_IMAGE_SIZES = setOf(28, 64)
private const val MAX_PROBABILITY_TOLERANCE = .1

internal enum class OutputInterpretation {
    PROBABILITIES,
    LOGITS,
}

internal data class ModelSpec(
    val width: Int = 28,
    val height: Int = 28,
    val isInverted: Boolean = true,
    val isNormalizedToInkBounds: Boolean = true,
    val inputMin: Float = 0f,
    val inputMax: Float = 1f,
    val inkThreshold: Int = 250,
    val paddingFraction: Float = .10f,
    val output: OutputInterpretation = OutputInterpretation.PROBABILITIES,
    val probabilityTolerance: Double = .01,
) {
    init {
        require(width == height && width in SUPPORTED_IMAGE_SIZES) {
            "Supported image sizes are 28x28 or 64x64"
        }
        require(inputMin.isFinite() && inputMax.isFinite() && inputMax > inputMin)
        require(inkThreshold in 1..MAX_PIXEL_CHANNEL && paddingFraction.isFinite() && paddingFraction in 0f..1f)
        require(probabilityTolerance > 0 && probabilityTolerance <= MAX_PROBABILITY_TOLERANCE)
    }
}

internal object OutputMath {
    fun probabilities(values: FloatArray, spec: ModelSpec): FloatArray {
        require(values.isNotEmpty() && values.all { it.isFinite() }) {
            "Model output contains empty or non-finite scores"
        }
        val scores =
            when (spec.output) {
                OutputInterpretation.PROBABILITIES -> {
                    require(values.all { it >= 0 }) { "Probability output contains negative values" }
                    val sum = values.sumOf { it.toDouble() }
                    require(sum > 0 && abs(sum - 1) <= spec.probabilityTolerance) {
                        "Expected probability sum within ${spec.probabilityTolerance} of 1; got $sum. " +
                            "Set LOGITS only for a logits export."
                    }
                    DoubleArray(values.size) { values[it].toDouble() }
                }
                OutputInterpretation.LOGITS -> {
                    val max = values.max().toDouble()
                    DoubleArray(values.size) { exp(values[it].toDouble() - max) }
                }
            }
        val sum = scores.sum()
        return FloatArray(scores.size) { (scores[it] / sum).toFloat() }
    }
}
