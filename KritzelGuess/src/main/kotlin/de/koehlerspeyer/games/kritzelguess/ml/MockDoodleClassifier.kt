/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ml

import android.graphics.Bitmap
import de.koehlerspeyer.games.kritzelguess.data.LabelCatalog

/**
 * Honest placeholder used when genuine model assets are absent.
 *
 * It deliberately emits no predictions. A target-aware simulator made the game appear to recognize arbitrary ink, which
 * is misleading and also leaks the answer into inference.
 */
internal class MockDoodleClassifier(override val catalog: LabelCatalog) : DoodleClassifier {
    override suspend fun classify(bitmap: Bitmap): List<Prediction> = predictions()

    internal fun predictions(): List<Prediction> = emptyList()
}
