/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess

import android.graphics.Bitmap
import android.graphics.BitmapFactory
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
    private const val CHANNEL_MASK = 255
    private const val INK_THRESHOLD = 180
    const val MAX_TIMED_DEVIATION = .03f

    fun draw(
        game: GameViewModel,
        target: String,
        onFrame: ((TraceProgress) -> Unit)? = null,
        timedDrawing: DrawingSnapshot? = null,
        onProgress: (Int) -> Unit,
    ): Int =
        draw(
            paper = game.tracedPaper(),
            target = target,
            onFrame = onFrame,
            timedDrawing = timedDrawing,
            onProgress = onProgress,
        )

    fun draw(
        paper: TracedPaper,
        target: String,
        onFrame: ((TraceProgress) -> Unit)? = null,
        timedDrawing: DrawingSnapshot? = null,
        onProgress: (Int) -> Unit,
    ): Int {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val area = DrawingTraceArea.read(paper)
        val drawing = area.fit(timedDrawing ?: reference(target, paper.brushWidth))
        val player = TouchReferencePlayer(paper = paper, area = area, isTimed = timedDrawing != null)
        val drawn = player.play(drawing = drawing, onFrame = onFrame, onProgress = onProgress)
        val actual = paper.document.snapshot()
        val deviation = timedDrawing?.let { maxTraceDeviation(drawing, actual) }
        val evidence =
            File(instrumentation.targetContext.filesDir, "drawing-trace").also {
                check(it.exists() || it.mkdirs())
            }
        File(evidence, "placement.json")
            .writeText(
                area
                    .report(actual)
                    .put("target", target)
                    .put("plannedStrokes", drawing.strokes.size)
                    .put("drawnStrokes", drawn)
                    .put("maxDeviation", deviation)
                    .put("plannedInk", area.report(drawing).getJSONArray("ink"))
                    .put("playback", player.report())
                    .toString(2) + "\n",
            )
        // Preserve placement evidence even when dispatch skipped a corner or a stroke.
        if (deviation != null) {
            verifyTimedDeviation(deviation)
            area.verify(actual)
        }
        return drawn
    }

    fun verifyTimedDeviation(deviation: Float) {
        check(deviation in 0f..MAX_TIMED_DEVIATION) {
            "Missed stroke detail (deviation $deviation, maximum $MAX_TIMED_DEVIATION)"
        }
    }

    private fun reference(target: String, brushWidth: Float): DrawingSnapshot {
        val assets = InstrumentationRegistry.getInstrumentation().targetContext.assets
        val bitmap = assets.open("references/$target.png").use { requireNotNull(BitmapFactory.decodeStream(it)) }
        return try {
            snapshot(bitmap = bitmap, target = target, brushWidth = brushWidth)
        } finally {
            bitmap.recycle()
        }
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
