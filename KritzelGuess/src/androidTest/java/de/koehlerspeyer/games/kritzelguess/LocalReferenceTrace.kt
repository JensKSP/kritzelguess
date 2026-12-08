/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.SystemClock
import androidx.test.platform.app.InstrumentationRegistry
import de.koehlerspeyer.games.kritzelguess.drawing.LOGICAL_SIZE
import de.koehlerspeyer.games.kritzelguess.game.GameViewModel

/** Test-only raster tracing drives the real drawing document, sampler, cadence and ONNX model. */
internal object LocalReferenceTrace {
    private const val BATCH_SIZE = 24
    private const val BATCH_DELAY_MS = 16L
    private const val ROW_STEP = 2
    private const val ENDPOINT_INSET = 1.5f
    private const val PIXEL_CENTER = .5f
    private const val CHANNEL_MASK = 255
    private const val INK_THRESHOLD = 180

    private data class Run(val left: Float, val right: Float, val y: Float)

    fun draw(game: GameViewModel, target: String, onProgress: (Int) -> Unit): Int {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val bitmap =
            instrumentation.targetContext.assets.open("references/$target.png").use {
                requireNotNull(BitmapFactory.decodeStream(it))
            }
        val runs =
            try {
                blackRuns(bitmap)
            } finally {
                bitmap.recycle()
            }
        var drawn = 0
        for (batch in runs.chunked(BATCH_SIZE)) {
            if (!game.state.value.isDrawingEnabled) break
            instrumentation.runOnMainSync {
                batch.forEach { run ->
                    if (game.state.value.isDrawingEnabled) {
                        game.begin(x = run.left, y = run.y)
                        if (run.right != run.left) game.point(x = run.right, y = run.y)
                        game.finish()
                        drawn++
                    }
                }
            }
            onProgress(drawn)
            SystemClock.sleep(BATCH_DELAY_MS)
        }
        return drawn
    }

    private fun blackRuns(bitmap: Bitmap): List<Run> {
        val pixels = IntArray(bitmap.width * bitmap.height)
        bitmap.getPixels(pixels, 0, bitmap.width, 0, 0, bitmap.width, bitmap.height)
        val scale = LOGICAL_SIZE / maxOf(a = bitmap.width, b = bitmap.height)
        val result = mutableListOf<Run>()
        for (y in 0 until bitmap.height step ROW_STEP) {
            var x = 0
            while (x < bitmap.width) {
                if (!isInk(pixels[y * bitmap.width + x])) {
                    x++
                    continue
                }
                val start = x
                while (x < bitmap.width && isInk(pixels[y * bitmap.width + x])) x++
                // The live inference brush already has thickness. Inset run endpoints rather
                // than expanding every source pixel by another full brush radius.
                val left = (start + ENDPOINT_INSET).coerceAtMost((start + x - 1) / 2f)
                val right = (x - 1 - ENDPOINT_INSET).coerceAtLeast(left)
                result +=
                    Run(
                        left = (left + PIXEL_CENTER) * scale,
                        right = (right + PIXEL_CENTER) * scale,
                        y = (y + PIXEL_CENTER) * scale,
                    )
            }
        }
        return result
    }

    private fun isInk(pixel: Int): Boolean = pixel and CHANNEL_MASK < INK_THRESHOLD
}
