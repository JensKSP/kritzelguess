/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess

import android.util.Log
import androidx.test.platform.app.InstrumentationRegistry
import de.koehlerspeyer.games.kritzelguess.data.DoodleExample
import de.koehlerspeyer.games.kritzelguess.data.DoodleExamples
import de.koehlerspeyer.games.kritzelguess.game.AnalysisToken
import de.koehlerspeyer.games.kritzelguess.game.InferenceMode
import de.koehlerspeyer.games.kritzelguess.game.RecognitionPolicy
import de.koehlerspeyer.games.kritzelguess.ml.AnalysisEngine
import de.koehlerspeyer.games.kritzelguess.ml.AnalysisRequest
import de.koehlerspeyer.games.kritzelguess.ml.ClassifierFactory
import de.koehlerspeyer.games.kritzelguess.ml.DoodleModel
import java.io.File
import java.util.zip.GZIPInputStream
import kotlinx.coroutines.runBlocking
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test

/** Opt-in asset preparation. The normal regression suite tests only the final bundled examples. */
class DoodleExampleCurationTest {
    @Test
    fun curateRecognizedExamples() = runBlocking {
        assumeTrue(InstrumentationRegistry.getArguments().getString("curateExamples") == "true")
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val candidates =
            File(context.filesDir, "doodle-candidates.json.gz").inputStream().use { source ->
                GZIPInputStream(source).bufferedReader().use { JSONObject(it.readText()) }
            }
        val selection = JSONObject()
        val failures = mutableListOf<String>()
        // Prefer a previously selected drawing when another difficulty also recognizes it.
        val preferred = mutableMapOf<String, String>()
        for (model in DoodleModel.entries) {
            val choices = JSONObject()
            selection.put(model.name, choices)
            ClassifierFactory(context.assets).create(InferenceMode.REAL, model).use { engine ->
                engine.info.catalog.ids.forEachIndexed { index, label ->
                    val key = DoodleExamples.labelKey(label)
                    val best =
                        select(
                            engine = engine,
                            label = label,
                            samples = candidates.getJSONArray(key),
                            preferred = preferred[key],
                        )
                    if (best == null) {
                        failures += "${model.name}: $label"
                    } else {
                        preferred[key] = best.getString("key_id")
                        choices.put(key, best)
                    }
                    if (index % 25 == 0) {
                        Log.i("DoodleExamples", "${model.name}: ${index + 1}/${engine.info.catalog.ids.size}")
                    }
                }
            }
        }
        File(context.filesDir, "doodle-selection.json").writeText(selection.toString(2))
        Log.i("DoodleExamples", "Unrecognized categories: $failures")
        assertTrue("No recognized example for: $failures", failures.isEmpty())
    }

    private suspend fun select(
        engine: AnalysisEngine,
        label: String,
        samples: JSONArray,
        preferred: String?,
    ): JSONObject? {
        val ordered =
            (0 until samples.length()).map(samples::getJSONObject).sortedByDescending {
                it.getString("key_id") == preferred
            }
        var best: JSONObject? = null
        var confidence = 0f
        for (sample in ordered) {
            val drawing = example(sample.getJSONArray("drawing")).toSnapshot()
            val predictions =
                engine
                    .analyze(
                        AnalysisRequest(
                            AnalysisToken(sessionId = 1, roundId = 1, editEpoch = 0, drawingRevision = 1),
                            drawing,
                        ),
                    )
                    .predictions
            if (RecognitionPolicy().recognizes(label, predictions) && predictions.first().confidence > confidence) {
                confidence = predictions.first().confidence
                best = JSONObject().put("key_id", sample.getString("key_id")).put("confidence", confidence)
            }
            if (confidence >= .80f) {
                break
            }
        }
        return best
    }

    private fun example(drawing: JSONArray): DoodleExample =
        DoodleExample(
            List(drawing.length()) { index ->
                val stroke = drawing.getJSONArray(index)
                val xs = stroke.getJSONArray(0)
                val ys = stroke.getJSONArray(1)
                ByteArray(xs.length() * 2) { point ->
                    (if (point % 2 == 0) xs.getInt(point / 2) else ys.getInt(point / 2)).toByte()
                }
            },
        )
}
