/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ml

import ai.onnxruntime.OnnxTensor
import ai.onnxruntime.OrtEnvironment
import ai.onnxruntime.OrtSession
import ai.onnxruntime.TensorInfo
import android.content.res.AssetManager
import java.io.FileInputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import java.nio.channels.FileChannel
import kotlin.math.exp

internal class ViTaminClassifier(assets: AssetManager) : AutoCloseable {
    private val environment = OrtEnvironment.getEnvironment().apply { setTelemetry(false) }
    private val labels = assets.open("ml/ids.txt").bufferedReader().use { it.readLines() }
    private val weights = coefficients(assets, "text-vectors.bin", labels.size * FEATURES)
    private val model =
        assets.openFd("ml/vision.onnx").use { asset ->
            FileInputStream(asset.fileDescriptor).channel.use { channel ->
                channel.map(FileChannel.MapMode.READ_ONLY, asset.startOffset, asset.declaredLength)
            }
        }
    private val session =
        OrtSession.SessionOptions().use { options ->
            options.setIntraOpNumThreads(4)
            options.setInterOpNumThreads(1)
            options.addConfigEntry("session.intra_op.allow_spinning", "0")
            environment.createSession(model, options)
        }

    init {
        try {
            require(labels.size == CANDIDATES && labels.toSet().size == labels.size)
            val input = session.inputInfo.getValue("pixel_values").info as TensorInfo
            require(input.shape.drop(1) == inputShape.drop(1))
            val output = session.outputInfo.values.single().info as TensorInfo
            require(output.shape.last() == FEATURES.toLong())
        } catch (failure: IllegalArgumentException) {
            session.close()
            throw failure
        }
    }

    fun rank(pixels: FloatBuffer): List<Prediction> =
        OnnxTensor.createTensor(environment, pixels, inputShape).use { tensor ->
            session.run(mapOf("pixel_values" to tensor)).use { result ->
                val feature = requireNotNull((result[0].value as Array<*>).single()) as FloatArray
                require(feature.size == FEATURES && feature.all(Float::isFinite))
                predictions(feature)
            }
        }

    private fun predictions(feature: FloatArray): List<Prediction> {
        val scores = FloatArray(labels.size)
        for (i in scores.indices) {
            var score = 0f
            for (j in feature.indices) score += weights[i * FEATURES + j] * feature[j]
            scores[i] = score
        }
        val top = scores.indices.sortedByDescending { scores[it] }
        val max = scores[top.first()]
        // Relative softmax display scores are uncalibrated. The game schedules each ranked suggestion separately.
        val total = scores.sumOf { exp(SCORE_SCALE * (it - max)) }
        return top.map { Prediction(labels[it], (exp(SCORE_SCALE * (scores[it] - max)) / total).toFloat()) }
    }

    override fun close() = session.close()

    private companion object {
        const val CANDIDATES = 950
        const val SCORE_SCALE = 50.0
        val inputShape = longArrayOf(1, 3, SketchInk.SIDE.toLong(), SketchInk.SIDE.toLong())
        const val FEATURES = 384

        fun coefficients(assets: AssetManager, name: String, size: Int): FloatArray {
            val bytes = assets.open("ml/$name").use { it.readBytes() }
            require(bytes.size == size * Float.SIZE_BYTES)
            return FloatArray(size).also {
                ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN).asFloatBuffer().get(it)
            }
        }
    }
}
