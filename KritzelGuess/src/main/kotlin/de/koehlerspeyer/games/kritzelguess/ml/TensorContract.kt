/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ml

internal data class TensorContract(
    val inputCount: Int,
    val outputCount: Int,
    val inputShape: IntArray,
    val outputShape: IntArray,
    val inputType: String,
    val outputType: String,
    val labels: Int,
)

internal fun ModelSpec.validate(contract: TensorContract) {
    with(contract) {
        require(inputCount == 1 && outputCount == 1) { "Expected exactly one input and one output tensor" }
        require(inputType == "FLOAT32" && outputType == "FLOAT32") {
            "Only FLOAT32 tensors are supported. INT8/UINT8 quantization scale/zero-point encoding " +
                "is not implemented; export a float32 model."
        }
        require(inputShape.contentEquals(intArrayOf(1, height, width, 1))) {
            "Expected FLOAT32 NHWC [1,$height,$width,1]; found ${inputShape.contentToString()}. " +
                "Configure ModelSpec to match training."
        }
        require(labels > 0 && outputShape.contentEquals(intArrayOf(1, labels))) {
            "Expected output [1,$labels] matching ml/labels.txt in exact export order; " +
                "found ${outputShape.contentToString()}"
        }
    }
}
