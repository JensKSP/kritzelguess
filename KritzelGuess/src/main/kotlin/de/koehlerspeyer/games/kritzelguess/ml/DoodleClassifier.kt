/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ml

import android.graphics.Bitmap
import de.koehlerspeyer.games.kritzelguess.data.LabelCatalog

internal interface DoodleClassifier : AutoCloseable {
    val catalog: LabelCatalog
    val labels
        get() = catalog.ids

    suspend fun classify(bitmap: Bitmap): List<Prediction>

    override fun close() = Unit
}
