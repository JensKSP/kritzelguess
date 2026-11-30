/*
 * Copyright (c) 2026 Jens Köhler <jens+turbodoodle@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package com.turbodoodle.game.ml

import android.content.res.AssetManager
import android.graphics.Bitmap
import com.turbodoodle.game.data.LabelCatalog
import com.turbodoodle.game.drawing.DrawingBitmapRenderer
import com.turbodoodle.game.drawing.DrawingSnapshot
import com.turbodoodle.game.game.InferenceMode

object AssetPolicy {
    fun useDemo(mode: InferenceMode, modelExists: Boolean, labelsExist: Boolean): Boolean {
        if (mode == InferenceMode.MOCK) return true
        if (mode == InferenceMode.AUTO && !modelExists && !labelsExist) return true
        require(modelExists && labelsExist) {
            "The selected real model requires both its weights and ordered labels. Supply genuine assets, or explicitly choose Continue in Demo."
        }
        return false
    }
}

enum class DoodleModel(
    val displayName: String,
    val classCount: Int,
    val maximumScore: Int,
    val recognitionThreshold: Float,
    val defaultFirstGuessDelayMs: Long,
    val defaultGuessIntervalMs: Long,
    val defaultRoundDurationMs: Long,
) {
    QUICK_DRAW_100("Quick Draw 100", 100, 1000, .80f, 3000, 3000, 30000),
    QUICK_DRAW_200("Quick Draw 200", 200, 1500, .25f, 4000, 3000, 45000),
    QUICK_DRAW_345("Sketchformer 345", 345, 2000, .25f, 5000, 3000, 60000),
}

private data class ModelAssets(val modelPath: String, val labelsPath: String, val spec: ModelSpec)

class ClassifierFactory(private val assets: AssetManager) {
    fun create(mode: InferenceMode, selection: DoodleModel = DoodleModel.QUICK_DRAW_345): AnalysisEngine {
        val files = assets.list("ml").orEmpty().toSet()
        val required =
            when (selection) {
                DoodleModel.QUICK_DRAW_100 -> setOf("turbodoodle.tflite", "labels.txt")
                DoodleModel.QUICK_DRAW_200 ->
                    setOf("quickdraw-raster-345.tflite", "quickdraw-345-labels.txt", "quickdraw-200-labels.txt")
                DoodleModel.QUICK_DRAW_345 -> setOf("sketchformer-345.tflite", "quickdraw-345-labels.txt")
            }
        if (mode != InferenceMode.MOCK && required.any { it in files } && !required.all { it in files }) {
            throw IllegalArgumentException("Incomplete ${selection.displayName} assets")
        }
        if (
            AssetPolicy.useDemo(
                mode,
                required.any { it.endsWith(".tflite") && it in files },
                required.filter { it.endsWith(".txt") }.all { it in files },
            )
        ) {
            val catalog = readCatalog("demo/labels.txt")
            return BitmapAnalysisEngine(ClassifierInfo(catalog, true), null, NoOpWritingDetector())
        }
        require(required.all { it in files }) { "Missing ${selection.displayName} assets" }
        try {
            if (selection == DoodleModel.QUICK_DRAW_345) {
                val modelCatalog = readCatalog("ml/quickdraw-345-labels.txt")
                val classifier = StrokeTFLiteDoodleClassifier(assets, modelCatalog)
                return StrokeAnalysisEngine(ClassifierInfo(modelCatalog, false), classifier)
            }
            val selected =
                if (selection == DoodleModel.QUICK_DRAW_100)
                    ModelAssets(
                        TFLiteDoodleClassifier.MODEL_PATH,
                        TFLiteDoodleClassifier.LABELS_PATH,
                        ModelSpec(inputMin = 0f, inputMax = 255f),
                    )
                else
                    ModelAssets(
                        TFLiteDoodleClassifier.MEDIUM_MODEL_PATH,
                        "ml/quickdraw-345-labels.txt",
                        ModelSpec(),
                    )
            val modelCatalog = readCatalog(selected.labelsPath)
            val gameCatalog =
                if (selection == DoodleModel.QUICK_DRAW_200) readCatalog("ml/quickdraw-200-labels.txt")
                else modelCatalog
            require(gameCatalog.ids.size == selection.classCount)
            val classifier =
                TFLiteDoodleClassifier(
                    assets,
                    modelCatalog,
                    selected.spec,
                    selected.modelPath,
                    gameCatalog,
                )
            val renderer =
                if (selection == DoodleModel.QUICK_DRAW_200) DrawingBitmapRenderer::renderForInference
                else DrawingBitmapRenderer::render
            return BitmapAnalysisEngine(
                ClassifierInfo(gameCatalog, false),
                classifier,
                NoOpWritingDetector(),
                renderer,
            )
        } catch (failure: Exception) {
            throw IllegalArgumentException("Invalid ${selection.displayName} assets: ${failure.message}", failure)
        }
    }

    private fun readCatalog(path: String) = assets.open(path).bufferedReader().use { LabelCatalog.parse(it.readText()) }
}

class BitmapAnalysisEngine(
    override val info: ClassifierInfo,
    private val real: DoodleClassifier?,
    private val detector: WritingDetector,
    private val renderer: (DrawingSnapshot) -> Bitmap = DrawingBitmapRenderer::render,
) : AnalysisEngine {
    private var demo: MockDoodleClassifier? = null

    override suspend fun analyze(request: AnalysisRequest): AnalysisResult {
        check(android.os.Looper.myLooper() != android.os.Looper.getMainLooper()) {
            "Inference must run off the UI thread"
        }
        if (request.drawing.isEmpty) return AnalysisResult(emptyList(), WritingDetection.Unavailable)
        val bitmap = renderer(request.drawing)
        try {
            val writing = detector.detect(request.drawing, bitmap)
            if (writing == WritingDetection.Detected) return AnalysisResult(emptyList(), writing)
            val classifier = real ?: (demo ?: MockDoodleClassifier(info.catalog).also { demo = it })
            return AnalysisResult(classifier.classify(bitmap), writing)
        } finally {
            bitmap.recycle()
        }
    }

    override fun close() {
        try {
            real?.close()
            demo?.close()
        } finally {
            detector.close()
        }
    }
}
