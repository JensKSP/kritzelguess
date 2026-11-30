/*
 * Copyright (c) 2026 Jens Köhler <jens+turbodoodle@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package com.turbodoodle.game.ml

import com.turbodoodle.game.game.InferenceMode
import org.junit.Assert.*
import org.junit.Test

class ModelContractTest {
    @Test
    fun validatesOnlyExactDeclaredFloatTensors() {
        fun validate(
            i: IntArray = intArrayOf(1, 28, 28, 1),
            o: IntArray = intArrayOf(1, 10),
            type: String = "FLOAT32",
            ins: Int = 1,
            outs: Int = 1,
        ) = ModelSpec().validate(ins, outs, i, o, type, "FLOAT32", 10)
        validate()
        listOf(
                intArrayOf(),
                intArrayOf(1, 28, 28),
                intArrayOf(1, 28, 28, 3),
                intArrayOf(2, 28, 28, 1),
                intArrayOf(1, 64, 64, 1),
            )
            .forEach {
                assertThrows(IllegalArgumentException::class.java) { validate(i = it) }
            }
        assertThrows(IllegalArgumentException::class.java) { validate(o = intArrayOf(10)) }
        assertThrows(IllegalArgumentException::class.java) { validate(o = intArrayOf(1, 11)) }
        assertThrows(IllegalArgumentException::class.java) { validate(ins = 2) }
        assertThrows(IllegalArgumentException::class.java) { validate(outs = 2) }
        listOf("UINT8", "INT8", "FLOAT16").forEach {
            val error = assertThrows(IllegalArgumentException::class.java) { validate(type = it) }
            assertTrue(error.message!!.contains("scale/zero-point"))
        }
        ModelSpec(64, 64).validate(1, 1, intArrayOf(1, 64, 64, 1), intArrayOf(1, 1), "FLOAT32", "FLOAT32", 1)
    }

    @Test
    fun probabilitiesAreNotSoftmaxedAndFullVectorIsNormalized() {
        val result = OutputMath.probabilities(floatArrayOf(.7f, .2f, .05f, .05f), ModelSpec())
        assertEquals(.7f, result[0], .00001f)
        assertEquals(1f, result.sum(), .00001f)
        assertTrue(result.take(3).sum() < 1f)
        val drift = OutputMath.probabilities(floatArrayOf(.7f, .295f), ModelSpec())
        assertEquals(1f, drift.sum(), .00001f)
    }

    @Test
    fun invalidProbabilityDistributionsRejected() {
        listOf(
                floatArrayOf(),
                floatArrayOf(Float.NaN),
                floatArrayOf(Float.POSITIVE_INFINITY),
                floatArrayOf(-.1f, 1.1f),
                floatArrayOf(0f, 0f),
                floatArrayOf(.7f, .1f),
                floatArrayOf(1.2f),
            )
            .forEach {
                assertThrows(IllegalArgumentException::class.java) { OutputMath.probabilities(it, ModelSpec()) }
            }
    }

    @Test
    fun logitsUseStableSoftmaxOnce() {
        val result =
            OutputMath.probabilities(
                floatArrayOf(10000f, 10000f, 9999f),
                ModelSpec(output = OutputInterpretation.LOGITS),
            )
        assertEquals(1f, result.sum(), .00001f)
        assertEquals(result[0], result[1], .00001f)
        assertTrue(result[0] > result[2])
    }

    @Test
    fun assetModesNeverSilentlyMaskInvalidRealConfiguration() {
        assertTrue(AssetPolicy.useDemo(InferenceMode.AUTO, false, false))
        assertFalse(AssetPolicy.useDemo(InferenceMode.AUTO, true, true))
        for (model in listOf(false, true)) for (labels in listOf(false, true)) {
            assertTrue(AssetPolicy.useDemo(InferenceMode.MOCK, model, labels))
            if (!model || !labels)
                assertThrows(IllegalArgumentException::class.java) {
                    AssetPolicy.useDemo(InferenceMode.REAL, model, labels)
                }
        }
        assertThrows(IllegalArgumentException::class.java) { AssetPolicy.useDemo(InferenceMode.AUTO, true, false) }
        assertThrows(IllegalArgumentException::class.java) { AssetPolicy.useDemo(InferenceMode.AUTO, false, true) }
    }
}
