/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess

import android.graphics.BitmapFactory
import android.os.Build
import android.util.Log
import androidx.compose.ui.geometry.Rect
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import de.koehlerspeyer.games.kritzelguess.drawing.DrawingBounds
import de.koehlerspeyer.games.kritzelguess.drawing.DrawingSnapshot
import de.koehlerspeyer.games.kritzelguess.drawing.ViewportTransform
import de.koehlerspeyer.games.kritzelguess.ml.Prediction
import de.koehlerspeyer.games.kritzelguess.ml.SketchInk
import de.koehlerspeyer.games.kritzelguess.ml.ViTaminClassifier
import java.io.File
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith

/** Real ONNX comparisons using the unobstructed areas measured by the actual screenshot captures. */
@RunWith(AndroidJUnit4::class)
class DrawingPlacementModelTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext

    @Test
    fun recognitionSurvivesPlacement() {
        assumeTrue(InstrumentationRegistry.getArguments().getString("placementRecognition") == "1")
        check(context.packageName.endsWith(".qa"))
        val captures =
            JSONObject(File(context.filesDir, "drawing-placement-captures.json").readText()).getJSONArray("captures")
        val profiles = (0 until captures.length()).map { profile(captures.getJSONObject(it)) }
        check(profiles.map { it.name }.toSet() == setOf("phone", "tablet", "tablet-portrait"))
        val ids = context.assets.open("ml/ids.txt").bufferedReader().use { it.readLines() }
        ViTaminClassifier(context.assets).use { model ->
            ids.forEachIndexed { index, target ->
                val source = snapshot(target)
                val baseline = model.rank(SketchInk.pixels(source))
                profiles.forEach { profile ->
                    val fitted = profile.area.fit(source)
                    val placed = model.rank(SketchInk.pixels(fitted))
                    profile.results.put(result(target = target, baseline = baseline, placed = placed))
                }
                if (index % 100 == 0) Log.i("KGPlacementModel", "Compared $index / ${ids.size}")
            }
        }
        var regressions = 0
        profiles.forEach { profile ->
            val report = report(profile)
            val directory = File(context.filesDir, "drawing-placement").also { check(it.exists() || it.mkdirs()) }
            File(directory, "${profile.name}.json").writeText(report.toString(2) + "\n")
            Log.i("KGPlacementModel", "${profile.name}: ${report.getJSONObject("summary")}")
            regressions += report.getJSONObject("summary").getInt("regressions")
        }
        assertTrue("Placement lost $regressions previously recognized drawings", regressions == 0)
    }

    private fun snapshot(target: String): DrawingSnapshot {
        val bitmap = context.assets.open("references/$target.png").use { checkNotNull(BitmapFactory.decodeStream(it)) }
        return try {
            LocalReferenceTrace.snapshot(bitmap = bitmap, target = target)
        } finally {
            bitmap.recycle()
        }
    }

    private fun profile(capture: JSONObject): Profile {
        check(capture.getString("package") == context.packageName)
        val placement = capture.getJSONObject("drawingPlacement")
        val canvas = rect(placement.getJSONArray("canvas"))
        val world = rect(placement.getJSONArray("world"))
        val controls = placement.getJSONArray("controls")
        val area =
            DrawingTraceArea(
                canvas = canvas,
                content = rect(placement.getJSONArray("content")),
                controls = (0 until controls.length()).map { rect(controls.getJSONArray(it)) },
                margin = placement.getDouble("marginPx").toFloat(),
                viewport =
                    ViewportTransform(
                        screenWidth = canvas.width,
                        screenHeight = canvas.height,
                        bounds =
                            DrawingBounds(
                                left = world.left,
                                top = world.top,
                                right = world.right,
                                bottom = world.bottom,
                            ),
                    ),
            )
        return Profile(name = capture.getString("profile"), area = area, capture = capture, results = JSONArray())
    }

    private fun result(target: String, baseline: List<Prediction>, placed: List<Prediction>): JSONObject =
        JSONObject()
            .put("id", target)
            .put("baselineRank", baseline.indexOfFirst { it.label == target } + 1)
            .put("placedRank", placed.indexOfFirst { it.label == target } + 1)
            .put("baselineTop5", JSONArray(baseline.take(5).map { it.label }))
            .put("placedTop5", JSONArray(placed.take(5).map { it.label }))

    private fun report(profile: Profile): JSONObject {
        val rows = (0 until profile.results.length()).map { profile.results.getJSONObject(it) }
        val baselineRecognized = rows.count { it.getInt("baselineRank") in 1..5 }
        val placedRecognized = rows.count { it.getInt("placedRank") in 1..5 }
        val regressions = rows.count { it.getInt("baselineRank") in 1..5 && it.getInt("placedRank") !in 1..5 }
        val sameTop5 = rows.count {
            it.getJSONArray("baselineTop5").toString() == it.getJSONArray("placedTop5").toString()
        }
        val bundle = context.assets.open("ml/manifest.json").bufferedReader().use { JSONObject(it.readText()) }
        return JSONObject()
            .put("device", "${Build.MANUFACTURER} ${Build.MODEL}")
            .put("androidApi", Build.VERSION.SDK_INT)
            .put("bundle", bundle)
            .put("capture", profile.capture)
            .put(
                "summary",
                JSONObject()
                    .put("total", rows.size)
                    .put("baselineTop5", baselineRecognized)
                    .put("placedTop5", placedRecognized)
                    .put("regressions", regressions)
                    .put("identicalTop5Lists", sameTop5),
            )
            .put("results", profile.results)
    }

    private fun rect(values: JSONArray) =
        Rect(
            left = values.getDouble(0).toFloat(),
            top = values.getDouble(1).toFloat(),
            right = values.getDouble(2).toFloat(),
            bottom = values.getDouble(3).toFloat(),
        )

    private data class Profile(
        val name: String,
        val area: DrawingTraceArea,
        val capture: JSONObject,
        val results: JSONArray,
    )
}
