/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ml

import android.content.res.AssetManager
import android.graphics.Bitmap
import android.os.Looper
import de.koehlerspeyer.games.kritzelguess.data.LabelCatalog
import de.koehlerspeyer.games.kritzelguess.drawing.DrawingBitmapRenderer
import de.koehlerspeyer.games.kritzelguess.drawing.DrawingSnapshot
import de.koehlerspeyer.games.kritzelguess.game.InferenceMode

internal object AssetPolicy {
    fun useDemo(mode: InferenceMode, modelExists: Boolean, labelsExist: Boolean): Boolean {
        val isAutomaticDemo = mode == InferenceMode.AUTO && !modelExists && !labelsExist
        if (mode == InferenceMode.MOCK || isAutomaticDemo) return true
        require(modelExists && labelsExist) {
            "The selected real model requires both its weights and ordered labels. " +
                "Supply genuine assets, or explicitly choose Continue in Demo."
        }
        return false
    }
}

private data class ModelAssets(val modelPath: String, val labelsPath: String, val spec: ModelSpec)

internal class ClassifierFactory(private val assets: AssetManager) {
    fun create(mode: InferenceMode, selection: DoodleModel = DoodleModel.QUICK_DRAW_345): AnalysisEngine {
        val files = assets.list("ml").orEmpty().toSet()
        val required =
            when (selection) {
                DoodleModel.QUICK_DRAW_100 -> setOf("kritzelguess.tflite", "labels.txt")
                DoodleModel.QUICK_DRAW_200 ->
                    setOf("quickdraw-raster-345.tflite", "quickdraw-345-labels.txt", "quickdraw-200-labels.txt")
                DoodleModel.QUICK_DRAW_345 -> setOf("sketchformer-345.tflite", "quickdraw-345-labels.txt")
            }
        val hasPartialAssets = required.any { it in files } && !required.all { it in files }
        require(mode == InferenceMode.MOCK || !hasPartialAssets) {
            "Incomplete ${selection.displayName} assets"
        }
        if (
            AssetPolicy.useDemo(
                mode = mode,
                modelExists = required.any { it.endsWith(".tflite") && it in files },
                labelsExist = required.filter { it.endsWith(".txt") }.all { it in files },
            )
        ) {
            val catalog = readCatalog("demo/labels.txt")
            return BitmapAnalysisEngine(ClassifierInfo(catalog, true), null, NoOpWritingDetector())
        }
        require(required.all { it in files }) { "Missing ${selection.displayName} assets" }
        return createReal(selection)
    }

    private fun createReal(selection: DoodleModel): AnalysisEngine {
        if (selection == DoodleModel.QUICK_DRAW_345) {
            val modelCatalog = readCatalog("ml/quickdraw-345-labels.txt")
            val classifier = StrokeTFLiteDoodleClassifier(assets, modelCatalog)
            return StrokeAnalysisEngine(ClassifierInfo(modelCatalog, false), classifier)
        }
        val selected =
            if (selection == DoodleModel.QUICK_DRAW_100) {
                ModelAssets(
                    modelPath = TFLiteDoodleClassifier.MODEL_PATH,
                    labelsPath = TFLiteDoodleClassifier.LABELS_PATH,
                    spec = ModelSpec(inputMin = 0f, inputMax = 255f),
                )
            } else {
                ModelAssets(
                    modelPath = TFLiteDoodleClassifier.MEDIUM_MODEL_PATH,
                    labelsPath = "ml/quickdraw-345-labels.txt",
                    spec = ModelSpec(),
                )
            }
        val modelCatalog = readCatalog(selected.labelsPath)
        val gameCatalog =
            if (selection == DoodleModel.QUICK_DRAW_200) {
                readCatalog("ml/quickdraw-200-labels.txt")
            } else {
                modelCatalog
            }
        require(gameCatalog.ids.size == selection.classCount)
        val classifier =
            TFLiteDoodleClassifier(
                assetManager = assets,
                modelCatalog = modelCatalog,
                spec = selected.spec,
                modelPath = selected.modelPath,
                catalog = gameCatalog,
            )
        val renderer =
            if (selection == DoodleModel.QUICK_DRAW_200) {
                DrawingBitmapRenderer::renderForInference
            } else {
                DrawingBitmapRenderer::render
            }
        return BitmapAnalysisEngine(
            info = ClassifierInfo(gameCatalog, false),
            real = classifier,
            detector = NoOpWritingDetector(),
            renderer = renderer,
        )
    }

    private fun readCatalog(path: String) = assets.open(path).bufferedReader().use { LabelCatalog.parse(it.readText()) }
}

internal class BitmapAnalysisEngine(
    override val info: ClassifierInfo,
    private val real: DoodleClassifier?,
    private val detector: WritingDetector,
    private val renderer: (DrawingSnapshot) -> Bitmap = DrawingBitmapRenderer::render,
) : AnalysisEngine {
    // The engine owns and closes this classifier in close().
    @Suppress("MissingUseCall")
    private val demoClassifier = if (real == null) MockDoodleClassifier(info.catalog) else null

    override suspend fun analyze(request: AnalysisRequest): AnalysisResult {
        check(Looper.myLooper() != Looper.getMainLooper()) {
            "Inference must run off the UI thread"
        }
        if (request.drawing.isEmpty) return AnalysisResult(emptyList(), WritingDetection.Unavailable)
        val bitmap = renderer(request.drawing)
        return try {
            val writing = detector.detect(request.drawing, bitmap)
            if (writing == WritingDetection.Detected) {
                AnalysisResult(emptyList(), writing)
            } else {
                val classifier = real ?: checkNotNull(demoClassifier)
                AnalysisResult(classifier.classify(bitmap), writing)
            }
        } finally {
            bitmap.recycle()
        }
    }

    override fun close() {
        try {
            real?.close()
            demoClassifier?.close()
        } finally {
            detector.close()
        }
    }
}
