/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess

import android.graphics.Bitmap
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.koehlerspeyer.games.kritzelguess.data.LabelCatalog
import de.koehlerspeyer.games.kritzelguess.drawing.DrawingDocument
import de.koehlerspeyer.games.kritzelguess.drawing.DrawingSnapshot
import de.koehlerspeyer.games.kritzelguess.game.AnalysisToken
import de.koehlerspeyer.games.kritzelguess.ml.AnalysisRequest
import de.koehlerspeyer.games.kritzelguess.ml.BitmapAnalysisEngine
import de.koehlerspeyer.games.kritzelguess.ml.ClassifierInfo
import de.koehlerspeyer.games.kritzelguess.ml.DoodleClassifier
import de.koehlerspeyer.games.kritzelguess.ml.Prediction
import de.koehlerspeyer.games.kritzelguess.ml.WritingDetection
import de.koehlerspeyer.games.kritzelguess.ml.WritingDetector
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class AnalysisPipelineTest {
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

    private fun request(document: DrawingDocument) =
        AnalysisRequest(
            AnalysisToken(sessionId = 1, roundId = 1, editEpoch = 1, drawingRevision = document.revision),
            document.snapshot(),
        )
}
