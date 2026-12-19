/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess

import android.graphics.BitmapFactory
import android.util.Log
import androidx.test.platform.app.InstrumentationRegistry
import de.koehlerspeyer.games.kritzelguess.drawing.DrawingDocument
import de.koehlerspeyer.games.kritzelguess.game.GameConfig
import de.koehlerspeyer.games.kritzelguess.ml.SketchInk
import de.koehlerspeyer.games.kritzelguess.ml.ViTaminClassifier
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BundledRecognitionTest {
    @Test
    fun allReferencesInTopFive() {
        val assets = InstrumentationRegistry.getInstrumentation().targetContext.assets
        val ids = assets.open("ml/ids.txt").bufferedReader().use { it.readLines() }
        assertEquals(ids.toSet(), assets.list("references").orEmpty().map { it.removeSuffix(".png") }.toSet())
        val failures = mutableListOf<String>()
        val weak = mutableListOf<String>()
        val ranks = IntArray(5)
        ViTaminClassifier(assets).use { model ->
            ids.forEach { id ->
                val bitmap = assets.open("references/$id.png").use { BitmapFactory.decodeStream(it) }
                val ranking =
                    try {
                        model.rank(SketchInk.normalized(bitmap))
                    } finally {
                        bitmap.recycle()
                    }
                val guesses = ranking.take(5).map { it.label }
                if (ranking.first { it.label == id }.confidence < GameConfig().minimumGuessConfidence) weak += id
                val rank = guesses.indexOf(id)
                if (rank < 0) failures += "$id: $guesses" else ranks[rank]++
            }
        }
        Log.i("KritzelGuess", "950 references, ranks 1–5: ${ranks.toList()}")
        assertEquals(failures.joinToString("\n"), 950, ranks.sum())
        // Seven references match their own answer too weakly on the desktop; device rounding may move a borderline one.
        Log.i("KritzelGuess", "References too weak to guess: $weak")
        assertTrue("Too weak to guess: $weak", weak.size <= MAX_WEAK_REFERENCES)
    }

    @Test
    fun dotMatchesNothing() {
        val document = DrawingDocument()
        document.begin(512f, 512f, 0)
        document.finish()
        val assets = InstrumentationRegistry.getInstrumentation().targetContext.assets
        val best = ViTaminClassifier(assets).use { it.rank(SketchInk.pixels(document.snapshot())).first() }
        assertTrue("A dot was guessed as $best", best.confidence < GameConfig().minimumGuessConfidence)
    }

    private companion object {
        const val MAX_WEAK_REFERENCES = 10
    }
}
