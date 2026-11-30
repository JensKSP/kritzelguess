/*
 * Copyright (c) 2026 Jens Köhler <jens+turbodoodle@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package com.turbodoodle.game

import android.graphics.Bitmap
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.turbodoodle.game.data.LabelCatalog
import com.turbodoodle.game.drawing.*
import com.turbodoodle.game.game.*
import com.turbodoodle.game.ml.*
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlinx.coroutines.*
import org.json.JSONArray
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class AnalysisPipelineTest {
    @Test
    fun sketchformerRecognizesRecordedDoodlesIndependentOfSurfaceGeometry() = runBlocking {
        withContext(Dispatchers.Default) {
            val instrumentation = InstrumentationRegistry.getInstrumentation()
            val assets = instrumentation.targetContext.assets
            val samples =
                JSONArray(
                    instrumentation.context.assets.open("quickdraw-vector-samples.json").bufferedReader().use {
                        it.readText()
                    },
                )
            val engine = ClassifierFactory(assets).create(InferenceMode.REAL, DoodleModel.QUICK_DRAW_345)
            var correct = 0
            try {
                repeat(samples.length()) { sampleIndex ->
                    val sample = samples.getJSONObject(sampleIndex)
                    val drawing = sample.getJSONArray("drawing")
                    val variants = listOf(180f to 100f, 180f to 650f, 700f to 100f, 700f to 650f)
                    var expectedTop: String? = null
                    variants.forEachIndexed { variant, (size, offset) ->
                        val document = DrawingDocument(if (variant % 2 == 0) 8f else 64f)
                        repeat(drawing.length()) { strokeIndex ->
                            val stroke = drawing.getJSONArray(strokeIndex)
                            val xs = stroke.getJSONArray(0)
                            val ys = stroke.getJSONArray(1)
                            if (xs.length() > 0) {
                                fun x(index: Int) = offset + xs.getDouble(index).toFloat() * size / 255f
                                fun y(index: Int) = 80f + ys.getDouble(index).toFloat() * size / 255f
                                document.begin(x(0), y(0), 0)
                                for (point in 1 until xs.length()) document.append(x(point), y(point), point.toLong())
                                document.finish()
                            }
                        }
                        val result =
                            engine.analyze(
                                AnalysisRequest(
                                    AnalysisToken(1, 1, 1, document.revision),
                                    document.snapshot(),
                                ),
                            )
                        val top = result.predictions.first().label
                        if (expectedTop == null) expectedTop = top else assertEquals(expectedTop, top)
                        if (variant == 0 && top == sample.getString("label")) correct++
                    }
                }
                assertTrue(
                    "Sketchformer recognized only $correct/${samples.length()} recorded doodles",
                    correct >= 45,
                )
            } finally {
                engine.close()
            }
        }
    }

    @Test
    fun separateRaster200ProfileRecognizesRecordedDoodles() = runBlocking {
        withContext(Dispatchers.Default) {
            val instrumentation = InstrumentationRegistry.getInstrumentation()
            val samples =
                JSONArray(
                    instrumentation.context.assets.open("quickdraw-vector-samples.json").bufferedReader().use {
                        it.readText()
                    },
                )
            val engine =
                ClassifierFactory(instrumentation.targetContext.assets)
                    .create(InferenceMode.REAL, DoodleModel.QUICK_DRAW_200)
            var correct = 0
            try {
                assertEquals(200, engine.info.catalog.ids.size)
                repeat(samples.length()) { sampleIndex ->
                    val sample = samples.getJSONObject(sampleIndex)
                    val document = DrawingDocument()
                    val drawing = sample.getJSONArray("drawing")
                    repeat(drawing.length()) { strokeIndex ->
                        val stroke = drawing.getJSONArray(strokeIndex)
                        val xs = stroke.getJSONArray(0)
                        val ys = stroke.getJSONArray(1)
                        document.begin(xs.getDouble(0).toFloat(), ys.getDouble(0).toFloat(), 0)
                        for (point in 1 until xs.length()) document.append(
                            xs.getDouble(point).toFloat(),
                            ys.getDouble(point).toFloat(),
                            point.toLong(),
                        )
                        document.finish()
                    }
                    val predictions =
                        engine
                            .analyze(
                                AnalysisRequest(
                                    AnalysisToken(1, 1, 1, document.revision),
                                    document.snapshot(),
                                ),
                            )
                            .predictions
                    assertEquals(200, predictions.size)
                    assertEquals(1f, predictions.sumOf { it.confidence.toDouble() }.toFloat(), .001f)
                    if (predictions.first().label == sample.getString("label")) correct++
                }
                assertTrue(
                    "Raster Medium recognized only $correct/${samples.length()} recorded doodles",
                    correct >= 25,
                )
            } finally {
                engine.close()
            }
        }
    }

    @Test
    fun writingPrecedesRecognitionAndResourcesCloseOnWorker() = runBlocking {
        withContext(Dispatchers.Default) {
            val events = mutableListOf<String>()
            val catalog = LabelCatalog.parse("cat")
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
            val engine = BitmapAnalysisEngine(ClassifierInfo(catalog, false), classifier, detector)
            val document =
                DrawingDocument().apply {
                    begin(512f, 512f, 0)
                    finish()
                }
            val result = engine.analyze(AnalysisRequest(AnalysisToken(1, 1, 1, 1), document.snapshot()))
            assertEquals(WritingDetection.Detected, result.writing)
            assertTrue(result.predictions.isEmpty())
            assertEquals(listOf("detect"), events)
            engine.close()
            assertEquals(listOf("detect", "classifier-close", "detector-close"), events)
        }
    }

    @Test
    fun shippedWeightsLoadAsRealAndRunFullVectorInference() = runBlocking {
        withContext(Dispatchers.Default) {
            val factory = ClassifierFactory(InstrumentationRegistry.getInstrumentation().targetContext.assets)
            val engine = factory.create(InferenceMode.AUTO, DoodleModel.QUICK_DRAW_100)
            assertFalse(engine.info.demo)
            assertEquals(100, engine.info.catalog.ids.size)
            val document =
                DrawingDocument().apply {
                    begin(300f, 300f, 0)
                    append(700f, 300f, 1)
                    append(700f, 700f, 2)
                    append(300f, 700f, 3)
                    append(300f, 300f, 4)
                    finish()
                }
            val result =
                engine.analyze(
                    AnalysisRequest(
                        AnalysisToken(1, 1, 1, document.revision),
                        document.snapshot(),
                    ),
                )
            assertEquals(100, result.predictions.size)
            assertEquals(1f, result.predictions.sumOf { it.confidence.toDouble() }.toFloat(), .001f)
            assertTrue(result.predictions.all { it.confidence.isFinite() && it.confidence in 0f..1f })
            engine.close()
        }
    }

    @Test
    fun bundledModelRecognizesAHandAuthoredFaceWithoutReceivingTheTarget() = runBlocking {
        withContext(Dispatchers.Default) {
            val assets = InstrumentationRegistry.getInstrumentation().targetContext.assets
            val catalog =
                assets.open(TFLiteDoodleClassifier.LABELS_PATH).bufferedReader().use {
                    LabelCatalog.parse(it.readText())
                }
            val classifier = TFLiteDoodleClassifier(assets, catalog, ModelSpec(inputMax = 255f))
            val document = DrawingDocument(48f)
            fun stroke(points: List<Pair<Float, Float>>) {
                document.begin(points.first().first, points.first().second, 0)
                points.drop(1).forEachIndexed { index, point ->
                    document.append(point.first, point.second, (index + 1).toLong())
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
            val bitmap = DrawingBitmapRenderer.render(document.snapshot())
            try {
                val predictions = classifier.classify(bitmap)
                assertEquals("face", predictions.first().label)
                assertTrue(
                    "Face confidence was ${predictions.first().confidence}",
                    predictions.first().confidence >= .70f,
                )
            } finally {
                bitmap.recycle()
                classifier.close()
            }
        }
    }
}
