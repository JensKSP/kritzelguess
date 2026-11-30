/*
 * Copyright (c) 2026 Jens Köhler <jens+turbodoodle@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package com.turbodoodle.game.ml

import kotlin.math.abs
import kotlin.math.exp

private val SUPPORTED_IMAGE_SIZES = setOf(28, 64)
private const val MAX_PROBABILITY_TOLERANCE = .1

enum class OutputInterpretation {
    PROBABILITIES,
    LOGITS,
}

data class ModelSpec(
    val width: Int = 28,
    val height: Int = 28,
    val invert: Boolean = true,
    val normalizeToInkBounds: Boolean = true,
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
        require(inkThreshold in 1..255 && paddingFraction.isFinite() && paddingFraction in 0f..1f)
        require(probabilityTolerance > 0 && probabilityTolerance <= MAX_PROBABILITY_TOLERANCE)
    }

    fun validate(
        inputCount: Int,
        outputCount: Int,
        inputShape: IntArray,
        outputShape: IntArray,
        inputType: String,
        outputType: String,
        labels: Int,
    ) {
        require(inputCount == 1 && outputCount == 1) { "Expected exactly one input and one output tensor" }
        require(inputType == "FLOAT32" && outputType == "FLOAT32") {
            "Only FLOAT32 tensors are supported. INT8/UINT8 quantization scale/zero-point encoding is not implemented; export a float32 model."
        }
        require(inputShape.contentEquals(intArrayOf(1, height, width, 1))) {
            "Expected FLOAT32 NHWC [1,$height,$width,1]; found ${inputShape.contentToString()}. Configure ModelSpec to match training."
        }
        require(labels > 0 && outputShape.contentEquals(intArrayOf(1, labels))) {
            "Expected output [1,$labels] matching ml/labels.txt in exact export order; found ${outputShape.contentToString()}"
        }
    }
}

object OutputMath {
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
                        "Expected probability sum within ${spec.probabilityTolerance} of 1; got $sum. Set LOGITS only for a logits export."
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
