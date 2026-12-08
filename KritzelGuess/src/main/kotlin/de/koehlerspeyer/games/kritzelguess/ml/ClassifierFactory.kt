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
import de.koehlerspeyer.games.kritzelguess.drawing.Stroke
import de.koehlerspeyer.games.kritzelguess.drawing.StrokePoint
import de.koehlerspeyer.games.kritzelguess.game.InferenceMode

internal class ClassifierFactory(private val assets: AssetManager) {
    // The coordinator owns the returned engine and closes it on its inference thread.
    @Suppress("MissingUseCall")
    fun create(mode: InferenceMode, selection: DrawingDifficulty = DrawingDifficulty.HARD): AnalysisEngine {
        check(Looper.myLooper() != Looper.getMainLooper())
        val pool =
            assets.open("ml/${selection.name.lowercase()}.txt").bufferedReader().use {
                LabelCatalog.parse(it.readText())
            }
        require(pool.ids.size == selection.classCount)
        if (mode == InferenceMode.MOCK) {
            return BitmapAnalysisEngine(ClassifierInfo(pool, true), null, NoOpWritingDetector())
        }
        return SketchAnalysisEngine(ClassifierInfo(pool, false), ViTaminClassifier(assets))
    }
}

internal class SketchAnalysisEngine(override val info: ClassifierInfo, private val model: ViTaminClassifier) :
    AnalysisEngine {
    override suspend fun warmUp() {
        check(Looper.myLooper() != Looper.getMainLooper())
        val sample =
            DrawingSnapshot(
                strokes =
                    listOf(Stroke(points = listOf(StrokePoint(x = 512f, y = 512f, timestampMs = 0)), width = 24f)),
                revision = 0,
                editEpoch = 0,
            )
        model.rank(SketchInk.pixels(sample))
    }

    override suspend fun analyze(request: AnalysisRequest): AnalysisResult {
        check(Looper.myLooper() != Looper.getMainLooper())
        val predictions = if (request.drawing.isEmpty) emptyList() else model.rank(SketchInk.pixels(request.drawing))
        return AnalysisResult(predictions, WritingDetection.Unavailable)
    }

    override fun close() = model.close()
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
