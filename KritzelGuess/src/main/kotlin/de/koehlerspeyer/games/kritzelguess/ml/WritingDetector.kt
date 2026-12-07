/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ml

import android.graphics.Bitmap
import de.koehlerspeyer.games.kritzelguess.drawing.DrawingSnapshot

internal enum class WritingDetection {
    Detected,
    NotDetected,
    Unavailable,
}

internal interface WritingDetector : AutoCloseable {
    suspend fun detect(snapshot: DrawingSnapshot, originalBitmap: Bitmap): WritingDetection

    override fun close() = Unit
}

internal class NoOpWritingDetector : WritingDetector {
    override suspend fun detect(snapshot: DrawingSnapshot, originalBitmap: Bitmap) = WritingDetection.Unavailable
}
