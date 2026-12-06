/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess

import android.util.Log
import androidx.test.platform.app.InstrumentationRegistry
import de.koehlerspeyer.games.kritzelguess.data.DoodleExamples
import de.koehlerspeyer.games.kritzelguess.game.AnalysisToken
import de.koehlerspeyer.games.kritzelguess.game.InferenceMode
import de.koehlerspeyer.games.kritzelguess.game.RecognitionPolicy
import de.koehlerspeyer.games.kritzelguess.ml.AnalysisRequest
import de.koehlerspeyer.games.kritzelguess.ml.ClassifierFactory
import de.koehlerspeyer.games.kritzelguess.ml.DoodleModel
import de.koehlerspeyer.games.kritzelguess.ml.WritingDetection
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DoodleExamplesTest {
    @Test
    fun allExamplesWinWithTheirModel() = runBlocking {
        val assets = InstrumentationRegistry.getInstrumentation().targetContext.assets
        val examples = DoodleExamples.read(assets)
        val failures = mutableListOf<String>()
        var checked = 0
        DoodleModel.entries.forEach { model ->
            ClassifierFactory(assets).create(InferenceMode.REAL, model).use { engine ->
                assertFalse(engine.info.isDemo)
                val selected = examples.getValue(model)
                val labels = engine.info.catalog.ids
                val expectedLabels = labels.map(DoodleExamples::labelKey).toSet()
                assertEquals(expectedLabels, selected.keys)
                labels.forEach { label ->
                    val drawing = selected.getValue(DoodleExamples.labelKey(label)).toSnapshot()
                    val result =
                        engine.analyze(
                            AnalysisRequest(
                                AnalysisToken(sessionId = 1, roundId = 1, editEpoch = 0, drawingRevision = 1),
                                drawing,
                            ),
                        )
                    if (
                        !RecognitionPolicy().recognizes(label, result.predictions) ||
                            result.writing == WritingDetection.Detected
                    ) {
                        val topLabel = result.predictions.firstOrNull()?.label.orEmpty()
                        failures += "${model.name}: $label -> $topLabel"
                    }
                    checked++
                }
                Log.i("DoodleExamples", "Verified ${model.classCount} examples with ${model.name}")
            }
        }
        assertEquals(645, checked)
        assertTrue("Bundled examples must win through the real game pipeline: $failures", failures.isEmpty())
    }

    @Test
    fun examplesFitSizeBudget() {
        val assets = InstrumentationRegistry.getInstrumentation().targetContext.assets
        val size = assets.open(DoodleExamples.ASSET_PATH).use { it.readBytes().size }
        assertTrue("Example asset is $size bytes", size <= 200 * 1024)
    }
}
