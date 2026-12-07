/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess

import android.graphics.BitmapFactory
import android.util.Log
import androidx.test.platform.app.InstrumentationRegistry
import de.koehlerspeyer.games.kritzelguess.ml.SketchInk
import de.koehlerspeyer.games.kritzelguess.ml.ViTaminClassifier
import org.junit.Assert.assertEquals
import org.junit.Test

class BundledRecognitionTest {
    @Test
    fun allReferencesInTopFive() {
        val assets = InstrumentationRegistry.getInstrumentation().targetContext.assets
        val ids = assets.open("ml/ids.txt").bufferedReader().use { it.readLines() }
        assertEquals(ids.toSet(), assets.list("references").orEmpty().map { it.removeSuffix(".png") }.toSet())
        val failures = mutableListOf<String>()
        val ranks = IntArray(5)
        ViTaminClassifier(assets).use { model ->
            ids.forEach { id ->
                val bitmap = assets.open("references/$id.png").use { BitmapFactory.decodeStream(it) }
                val guesses =
                    try {
                        model.rank(SketchInk.normalized(bitmap)).take(5).map { it.label }
                    } finally {
                        bitmap.recycle()
                    }
                val rank = guesses.indexOf(id)
                if (rank < 0) failures += "$id: $guesses" else ranks[rank]++
            }
        }
        Log.i("KritzelGuess", "950 references, ranks 1–5: ${ranks.toList()}")
        assertEquals(failures.joinToString("\n"), 950, ranks.sum())
    }
}
