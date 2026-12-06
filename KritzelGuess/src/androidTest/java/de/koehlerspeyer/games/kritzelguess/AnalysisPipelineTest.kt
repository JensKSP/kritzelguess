/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess

import android.graphics.Bitmap
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import de.koehlerspeyer.games.kritzelguess.data.LabelCatalog
import de.koehlerspeyer.games.kritzelguess.drawing.DrawingBitmapRenderer
import de.koehlerspeyer.games.kritzelguess.drawing.DrawingDocument
import de.koehlerspeyer.games.kritzelguess.drawing.DrawingSnapshot
import de.koehlerspeyer.games.kritzelguess.game.AnalysisToken
import de.koehlerspeyer.games.kritzelguess.game.InferenceMode
import de.koehlerspeyer.games.kritzelguess.ml.AnalysisEngine
import de.koehlerspeyer.games.kritzelguess.ml.AnalysisRequest
import de.koehlerspeyer.games.kritzelguess.ml.BitmapAnalysisEngine
import de.koehlerspeyer.games.kritzelguess.ml.ClassifierFactory
import de.koehlerspeyer.games.kritzelguess.ml.ClassifierInfo
import de.koehlerspeyer.games.kritzelguess.ml.DoodleClassifier
import de.koehlerspeyer.games.kritzelguess.ml.DoodleModel
import de.koehlerspeyer.games.kritzelguess.ml.ModelSpec
import de.koehlerspeyer.games.kritzelguess.ml.Prediction
import de.koehlerspeyer.games.kritzelguess.ml.TFLiteDoodleClassifier
import de.koehlerspeyer.games.kritzelguess.ml.WritingDetection
import de.koehlerspeyer.games.kritzelguess.ml.WritingDetector
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlinx.coroutines.runBlocking
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class AnalysisPipelineTest {
    // Instrumentation tests already run off the UI thread; each engine stays on that thread.
    @Test
    fun strokeGeometryInvariant() = runBlocking {
        val assets = InstrumentationRegistry.getInstrumentation().targetContext.assets
        val samples = recordedSamples()
        ClassifierFactory(assets).create(InferenceMode.REAL, DoodleModel.QUICK_DRAW_345).use { engine ->
            var correct = 0
            repeat(samples.length()) { index ->
                if (checkGeometryVariants(engine, samples.getJSONObject(index))) correct++
            }
            assertTrue("Sketchformer recognized only $correct/${samples.length()} recorded doodles", correct >= 45)
        }
    }

    private suspend fun checkGeometryVariants(engine: AnalysisEngine, sample: JSONObject): Boolean {
        val variants = listOf(180f to 100f, 180f to 650f, 700f to 100f, 700f to 650f)
        val predictions = variants.mapIndexed { index, (size, offset) ->
            val geometry =
                SampleGeometry(
                    size = size,
                    offsetX = offset,
                    offsetY = 80f,
                    brushWidth = if (index % 2 == 0) 8f else 64f,
                )
            val document = sampleDocument(sample.getJSONArray("drawing"), geometry)
            engine.analyze(request(document)).predictions.first().label
        }
        predictions.drop(1).forEach { assertEquals(predictions.first(), it) }
        return predictions.first() == sample.getString("label")
    }

    @Test
    fun raster200RecognizesDoodles() = runBlocking {
        val assets = InstrumentationRegistry.getInstrumentation().targetContext.assets
        val samples = recordedSamples()
        ClassifierFactory(assets).create(InferenceMode.REAL, DoodleModel.QUICK_DRAW_200).use { engine ->
            var correct = 0
            assertEquals(200, engine.info.catalog.ids.size)
            repeat(samples.length()) { index ->
                val sample = samples.getJSONObject(index)
                val document = sampleDocument(sample.getJSONArray("drawing"))
                val predictions = engine.analyze(request(document)).predictions
                assertEquals(200, predictions.size)
                assertEquals(1f, predictions.sumOf { it.confidence.toDouble() }.toFloat(), .001f)
                if (predictions.first().label == sample.getString("label")) correct++
            }
            assertTrue("Raster Medium recognized only $correct/${samples.length()} recorded doodles", correct >= 25)
        }
    }

    @Test
    fun writingPrecedesObjectInference() = runBlocking {
        val events = mutableListOf<String>()
        val catalog = LabelCatalog.parse("cat")
        // BitmapAnalysisEngine owns and closes these collaborators; assertions check that exact order.
        @Suppress("MissingUseCall")
        val classifier =
            object : DoodleClassifier {
                override val catalog = catalog

                override suspend fun classify(bitmap: Bitmap): List<Prediction> {
                    events.add("classify")
                    return listOf(Prediction("cat", 1f))
                }

                override fun close() {
                    events.add("classifier-close")
                }
            }
        @Suppress("MissingUseCall")
        val detector =
            object : WritingDetector {
                override suspend fun detect(snapshot: DrawingSnapshot, originalBitmap: Bitmap): WritingDetection {
                    assertEquals(512, originalBitmap.width)
                    assertFalse(snapshot.isEmpty)
                    events.add("detect")
                    return WritingDetection.Detected
                }

                override fun close() {
                    events.add("detector-close")
                }
            }
        BitmapAnalysisEngine(ClassifierInfo(catalog, false), classifier, detector).use { engine ->
            val document =
                DrawingDocument().apply {
                    begin(512f, 512f, 0)
                    finish()
                }
            val result = engine.analyze(request(document))
            assertEquals(WritingDetection.Detected, result.writing)
            assertTrue(result.predictions.isEmpty())
            assertEquals(listOf("detect"), events)
        }
        assertEquals(listOf("detect", "classifier-close", "detector-close"), events)
    }

    @Test
    fun realWeightsAndFullVector() = runBlocking {
        val factory = ClassifierFactory(InstrumentationRegistry.getInstrumentation().targetContext.assets)
        factory.create(InferenceMode.AUTO, DoodleModel.QUICK_DRAW_100).use { engine ->
            assertFalse(engine.info.isDemo)
            assertEquals(100, engine.info.catalog.ids.size)
            val document =
                DrawingDocument().apply {
                    begin(300f, 300f, 0)
                    append(x = 700f, y = 300f, time = 1)
                    append(700f, 700f, 2)
                    append(x = 300f, y = 700f, time = 3)
                    append(300f, 300f, 4)
                    finish()
                }
            val result = engine.analyze(request(document))
            assertEquals(100, result.predictions.size)
            assertEquals(1f, result.predictions.sumOf { it.confidence.toDouble() }.toFloat(), .001f)
            assertTrue(result.predictions.all { it.confidence.isFinite() && it.confidence in 0f..1f })
        }
    }

    @Test
    fun faceRecognizedWithoutTarget() = runBlocking {
        val assets = InstrumentationRegistry.getInstrumentation().targetContext.assets
        val catalog =
            assets.open(TFLiteDoodleClassifier.LABELS_PATH).bufferedReader().use {
                LabelCatalog.parse(it.readText())
            }
        TFLiteDoodleClassifier(assets, catalog, ModelSpec(inputMax = 255f)).use { classifier ->
            val bitmap = DrawingBitmapRenderer.render(faceDocument().snapshot())
            try {
                val predictions = classifier.classify(bitmap)
                assertEquals("face", predictions.first().label)
                assertTrue(
                    "Face confidence was ${predictions.first().confidence}",
                    predictions.first().confidence >= .70f,
                )
            } finally {
                bitmap.recycle()
            }
        }
    }

    private fun faceDocument(): DrawingDocument {
        val document = DrawingDocument(48f)
        fun stroke(points: List<Pair<Float, Float>>) {
            document.begin(x = points.first().first, y = points.first().second, time = 0)
            points.drop(1).forEachIndexed { index, point ->
                document.append(x = point.first, y = point.second, time = (index + 1).toLong())
            }
            document.finish()
        }
        stroke(
            (0..48).map { index ->
                val angle = index * 2.0 * PI / 48.0
                (512 + 320 * cos(angle)).toFloat() to (512 + 320 * sin(angle)).toFloat()
            },
        )
        stroke(listOf(400f to 440f))
        stroke(listOf(624f to 440f))
        stroke(
            (0..20).map { index ->
                val angle = PI * index / 20.0
                (512 - 170 * cos(angle)).toFloat() to (545 + 130 * sin(angle)).toFloat()
            },
        )
        return document
    }

    private data class SampleGeometry(
        val size: Float = 255f,
        val offsetX: Float = 0f,
        val offsetY: Float = 0f,
        val brushWidth: Float = 24f,
    )

    private fun sampleDocument(drawing: JSONArray, geometry: SampleGeometry = SampleGeometry()): DrawingDocument {
        val document = DrawingDocument(geometry.brushWidth)
        repeat(drawing.length()) { strokeIndex ->
            val stroke = drawing.getJSONArray(strokeIndex)
            val xs = stroke.getJSONArray(0)
            val ys = stroke.getJSONArray(1)
            if (xs.length() > 0) {
                fun x(index: Int) = geometry.offsetX + xs.getDouble(index).toFloat() * geometry.size / 255f
                fun y(index: Int) = geometry.offsetY + ys.getDouble(index).toFloat() * geometry.size / 255f
                document.begin(x = x(0), y = y(0), time = 0)
                for (point in 1 until xs.length()) document.append(x = x(point), y = y(point), time = point.toLong())
                document.finish()
            }
        }
        return document
    }

    private fun request(document: DrawingDocument) =
        AnalysisRequest(
            AnalysisToken(sessionId = 1, roundId = 1, editEpoch = 1, drawingRevision = document.revision),
            document.snapshot(),
        )

    private fun recordedSamples(): JSONArray {
        val assets = InstrumentationRegistry.getInstrumentation().context.assets
        return assets.open("quickdraw-vector-samples.json").bufferedReader().use { JSONArray(it.readText()) }
    }
}
