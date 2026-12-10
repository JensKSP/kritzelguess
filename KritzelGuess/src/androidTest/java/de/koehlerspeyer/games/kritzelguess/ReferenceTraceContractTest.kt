/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.os.Looper
import android.util.Log
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import de.koehlerspeyer.games.kritzelguess.ml.Prediction
import de.koehlerspeyer.games.kritzelguess.ml.SketchInk
import de.koehlerspeyer.games.kritzelguess.ml.ViTaminClassifier
import java.io.File
import java.nio.FloatBuffer
import kotlin.math.roundToInt
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/** Compares reference reconstruction before screen placement with its source using the native classifier. */
@RunWith(AndroidJUnit4::class)
class ReferenceTraceContractTest {
    @Test
    fun compassTraceKeepsRecognition() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        check(context.packageName.endsWith(".qa")) { "Diagnostic artifacts require the isolated QA package" }
        assertNotEquals(Looper.getMainLooper(), Looper.myLooper())
        val target = InstrumentationRegistry.getArguments().getString("referenceTarget") ?: "drawing_compass"
        val ids = context.assets.open("ml/ids.txt").bufferedReader().use { it.readLines() }
        require(target in ids)
        val source =
            context.assets.open("references/$target.png").use {
                checkNotNull(BitmapFactory.decodeStream(it))
            }
        val output = File(context.filesDir, "reference-trace-contract").also { check(it.exists() || it.mkdirs()) }
        try {
            assertEquals(SketchInk.SIDE, source.width)
            assertEquals(SketchInk.SIDE, source.height)
            val drawing = LocalReferenceTrace.snapshot(bitmap = source, target = target)
            val originalInput = SketchInk.normalized(source)
            val tracedInput = SketchInk.pixels(drawing)
            ModelInputPng.save(originalInput, File(output, "$target-original-input.png"))
            ModelInputPng.save(tracedInput, File(output, "$target-trace-input.png"))
            ViTaminClassifier(context.assets).use { model ->
                val original = model.rank(originalInput)
                val traced = model.rank(tracedInput)
                val report =
                    report(
                        target = target,
                        original = original,
                        traced = traced,
                        strokes = drawing.strokes.size,
                    )
                File(output, "$target-ranks.json").writeText(report.toString(2))
                Log.i("KGTraceContract", report.toString())
                assertTrue("Original reference is absent from top five: $report", rank(original, target) in 1..TOP_FIVE)
                assertTrue("Live trace is absent from top five: $report", rank(traced, target) in 1..TOP_FIVE)
            }
        } finally {
            source.recycle()
        }
    }

    private fun report(target: String, original: List<Prediction>, traced: List<Prediction>, strokes: Int): JSONObject =
        JSONObject().apply {
            put("target", target)
            put("strokeCount", strokes)
            put("inputSide", SketchInk.SIDE)
            put("originalTargetRank", rank(original, target))
            put("traceTargetRank", rank(traced, target))
            put("originalTop10", topTen(original))
            put("traceTop10", topTen(traced))
        }

    private fun rank(predictions: List<Prediction>, target: String): Int =
        predictions.indexOfFirst { it.label == target } + 1

    private fun topTen(predictions: List<Prediction>): JSONArray =
        JSONArray(
            predictions.take(TOP_TEN).map {
                JSONObject().put("label", it.label).put("confidence", it.confidence)
            },
        )

    private companion object {
        const val TOP_FIVE = 5
        const val TOP_TEN = 10
    }
}

/** Inverse of the published SketchInk RGB normalization, solely for viewing the actual CHW input buffer. */
private object ModelInputPng {
    private const val CHANNELS = 3
    private const val CHANNEL_MAX = 255
    private const val PNG_QUALITY = 100
    private val means = floatArrayOf(.48145466f, .4578275f, .40821073f)
    private val deviations = floatArrayOf(.26862954f, .26130258f, .27577711f)

    fun save(input: FloatBuffer, path: File) {
        val plane = SketchInk.SIDE * SketchInk.SIDE
        require(input.capacity() == CHANNELS * plane)
        val pixels = input.duplicate().apply { rewind() }
        val colors =
            IntArray(plane) { index ->
                Color.rgb(
                    channel(pixels = pixels, plane = plane, index = index, channel = 0),
                    channel(pixels = pixels, plane = plane, index = index, channel = 1),
                    channel(pixels = pixels, plane = plane, index = index, channel = 2),
                )
            }
        val image = Bitmap.createBitmap(colors, SketchInk.SIDE, SketchInk.SIDE, Bitmap.Config.ARGB_8888)
        try {
            path.outputStream().use { check(image.compress(Bitmap.CompressFormat.PNG, PNG_QUALITY, it)) }
        } finally {
            image.recycle()
        }
    }

    private fun channel(pixels: FloatBuffer, plane: Int, index: Int, channel: Int): Int {
        val normalized = pixels.get(channel * plane + index)
        return ((normalized * deviations[channel] + means[channel]) * CHANNEL_MAX)
            .roundToInt()
            .coerceIn(minimumValue = 0, maximumValue = CHANNEL_MAX)
    }
}
