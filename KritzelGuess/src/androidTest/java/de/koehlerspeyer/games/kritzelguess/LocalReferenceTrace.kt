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
import de.koehlerspeyer.games.kritzelguess.drawing.DrawingSnapshot
import de.koehlerspeyer.games.kritzelguess.drawing.LOGICAL_SIZE
import de.koehlerspeyer.games.kritzelguess.drawing.Stroke
import de.koehlerspeyer.games.kritzelguess.drawing.StrokePoint
import de.koehlerspeyer.games.kritzelguess.game.GameConfig
import de.koehlerspeyer.games.kritzelguess.game.GameViewModel
import java.io.File

/** Test-only reference tracing drives the real drawing document, sampler, cadence and ONNX model. */
internal object LocalReferenceTrace {
    private const val BATCH_SIZE = 24
    private const val BATCH_DELAY_MS = 16L
    private const val CHANNEL_MASK = 255
    private const val INK_THRESHOLD = 180

    fun draw(game: GameViewModel, target: String, onProgress: (Int) -> Unit): Int {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val area = DrawingTraceArea.read(game)
        val bitmap =
            instrumentation.targetContext.assets.open("references/$target.png").use {
                requireNotNull(BitmapFactory.decodeStream(it))
            }
        val drawing =
            try {
                area.fit(snapshot(bitmap = bitmap, target = target, brushWidth = game.config.brushWidth))
            } finally {
                bitmap.recycle()
            }
        var drawn = 0
        for (batch in drawing.strokes.chunked(BATCH_SIZE)) {
            if (!game.state.value.isDrawingEnabled) break
            instrumentation.runOnMainSync {
                batch.forEach { stroke ->
                    if (game.state.value.isDrawingEnabled) {
                        val first = stroke.points.first()
                        game.begin(x = first.x, y = first.y)
                        stroke.points.drop(1).forEach { point -> game.point(x = point.x, y = point.y) }
                        game.finish()
                        drawn++
                    }
                }
            }
            onProgress(drawn)
            SystemClock.sleep(BATCH_DELAY_MS)
        }
        val evidence =
            File(instrumentation.targetContext.filesDir, "drawing-trace").also {
                check(it.exists() || it.mkdirs())
            }
        File(evidence, "placement.json")
            .writeText(
                area
                    .report(drawing)
                    .put("target", target)
                    .put("plannedStrokes", drawing.strokes.size)
                    .put("drawnStrokes", drawn)
                    .toString(2) + "\n",
            )
        return drawn
    }

    /** Shared source geometry; live traces additionally fit the measured unobstructed screen area. */
    fun snapshot(bitmap: Bitmap, target: String, brushWidth: Float = GameConfig().brushWidth): DrawingSnapshot =
        ReferenceFixtures.originalSnapshot(target = target, bitmap = bitmap, brushWidth = brushWidth)
            ?: rasterSnapshot(bitmap = bitmap, brushWidth = brushWidth)

    private fun rasterSnapshot(bitmap: Bitmap, brushWidth: Float): DrawingSnapshot {
        val pixels = IntArray(bitmap.width * bitmap.height)
        bitmap.getPixels(pixels, 0, bitmap.width, 0, 0, bitmap.width, bitmap.height)
        val foreground = BooleanArray(pixels.size) { isInk(pixels[it]) }
        val centerline = ReferenceCenterline.thin(foreground, width = bitmap.width, height = bitmap.height)
        val scale = LOGICAL_SIZE / maxOf(a = bitmap.width, b = bitmap.height)
        val strokes =
            ReferencePolylines.trace(centerline, width = bitmap.width, height = bitmap.height).map { path ->
                val points =
                    ReferenceRidge.refine(
                            path = path,
                            pixels = pixels,
                            width = bitmap.width,
                            height = bitmap.height,
                        )
                        .map { point ->
                            StrokePoint(
                                x = point.x.toFloat() * scale,
                                y = point.y.toFloat() * scale,
                                timestampMs = 0,
                            )
                        }
                Stroke(points = points, width = brushWidth)
            }
        return DrawingSnapshot(strokes = strokes, revision = 0, editEpoch = 0)
    }

    private fun isInk(pixel: Int): Boolean = pixel and CHANNEL_MASK < INK_THRESHOLD
}
