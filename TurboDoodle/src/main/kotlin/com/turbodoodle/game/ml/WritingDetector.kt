/*
 * Copyright (c) 2026 Jens Köhler <jens+turbodoodle@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package com.turbodoodle.game.ml

import android.graphics.Bitmap
import com.turbodoodle.game.drawing.DrawingSnapshot

enum class WritingDetection {
    Detected,
    NotDetected,
    Unavailable,
}

interface WritingDetector : AutoCloseable {
    suspend fun detect(snapshot: DrawingSnapshot, originalBitmap: Bitmap): WritingDetection

    override fun close() = Unit
}

class NoOpWritingDetector : WritingDetector {
    override suspend fun detect(snapshot: DrawingSnapshot, originalBitmap: Bitmap) = WritingDetection.Unavailable
}
