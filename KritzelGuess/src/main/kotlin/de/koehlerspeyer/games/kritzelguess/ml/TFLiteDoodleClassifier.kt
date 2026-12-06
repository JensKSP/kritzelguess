/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ml

import android.content.res.AssetManager
import android.graphics.Bitmap
import de.koehlerspeyer.games.kritzelguess.data.LabelCatalog
import java.io.FileInputStream
import java.nio.channels.FileChannel
import org.tensorflow.lite.Interpreter

/** Construct, call, and close exclusively on the coordinator's owned worker. */
internal class TFLiteDoodleClassifier(
    assetManager: AssetManager,
    private val modelCatalog: LabelCatalog,
    private val spec: ModelSpec = ModelSpec(),
    private val modelPath: String = MODEL_PATH,
    override val catalog: LabelCatalog = modelCatalog,
) : DoodleClassifier {
    private val interpreter = loadValidated(assetManager)
    private val preprocessor = DrawingPreprocessor(spec)
    private val output = Array(1) { FloatArray(modelCatalog.ids.size) }
    private val included = catalog.ids.toHashSet()

    private fun loadValidated(assets: AssetManager): Interpreter {
        val model =
            assets.openFd(modelPath).use { descriptor ->
                FileInputStream(descriptor.fileDescriptor).channel.use { channel ->
                    channel.map(FileChannel.MapMode.READ_ONLY, descriptor.startOffset, descriptor.declaredLength)
                }
            }
        val runtime = Interpreter(model, Interpreter.Options().setNumThreads(2))
        var isValidated = false
        try {
            spec.validate(
                TensorContract(
                    inputCount = runtime.inputTensorCount,
                    outputCount = runtime.outputTensorCount,
                    inputShape = runtime.getInputTensor(0).shape(),
                    outputShape = runtime.getOutputTensor(0).shape(),
                    inputType = runtime.getInputTensor(0).dataType().name,
                    outputType = runtime.getOutputTensor(0).dataType().name,
                    labels = modelCatalog.ids.size,
                ),
            )
            require(catalog.ids.all { it in modelCatalog.ids })
            isValidated = true
            return runtime
        } finally {
            if (!isValidated) runtime.close()
        }
    }

    override suspend fun classify(bitmap: Bitmap): List<Prediction> {
        val prepared = preprocessor.preprocess(bitmap)
        if (prepared is PreprocessedDrawing.Empty) return emptyList()
        interpreter.run((prepared as PreprocessedDrawing.Tensor).buffer, output)
        val probabilities = OutputMath.probabilities(output[0], spec)
        val selected = modelCatalog.ids.indices.filter { modelCatalog.ids[it] in included }
        val selectedSum = selected.sumOf { probabilities[it].toDouble() }.toFloat()
        require(selectedSum.isFinite() && selectedSum > 0f)
        return selected
            .map { Prediction(modelCatalog.ids[it], probabilities[it] / selectedSum) }
            .sortedByDescending { it.confidence }
    }

    override fun close() = interpreter.close()

    companion object {
        const val MODEL_PATH = "ml/kritzelguess.tflite"
        const val LABELS_PATH = "ml/labels.txt"
        const val MEDIUM_MODEL_PATH = "ml/quickdraw-raster-345.tflite"
    }
}
