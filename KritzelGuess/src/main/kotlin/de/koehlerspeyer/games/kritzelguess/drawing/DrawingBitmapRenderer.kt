/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.drawing

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import androidx.core.graphics.createBitmap
import androidx.core.graphics.withSave

internal object DrawingBitmapRenderer {
    const val SIZE = 512

    fun render(snapshot: DrawingSnapshot): Bitmap = render(snapshot, null)

    /**
     * The visible brush is intentionally constant on screen. For 28px model input that makes large drawings almost
     * disappear after downsampling. Keep display and inference geometry separate and render model ink at a stable
     * proportion of the drawn object's longest side.
     */
    fun renderForInference(snapshot: DrawingSnapshot): Bitmap {
        val points = snapshot.strokes.flatMap { it.points }
        if (points.isEmpty()) return render(snapshot)
        val width = (points.maxOf { it.x } - points.minOf { it.x }).coerceAtLeast(0f)
        val height = (points.maxOf { it.y } - points.minOf { it.y }).coerceAtLeast(0f)
        val inferenceWidth = (maxOf(a = width, b = height) * (16f / 255f)).coerceAtLeast(4f)
        return render(snapshot, inferenceWidth)
    }

    private fun render(snapshot: DrawingSnapshot, widthOverride: Float?): Bitmap {
        val bitmap = createBitmap(SIZE, SIZE, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(Color.WHITE)
        val bounds = drawingBounds { block ->
            snapshot.strokes.forEach {
                block(it.points, widthOverride ?: it.width)
            }
        }
        val side = maxOf(a = bounds.width, b = bounds.height)
        canvas.scale(SIZE / side, SIZE / side)
        canvas.translate((side - bounds.width) / 2 - bounds.left, (side - bounds.height) / 2 - bounds.top)
        snapshot.strokes.forEach { drawStroke(canvas, it.points, widthOverride ?: it.width) }
        return bitmap
    }

    /** Draws the strokes framed as on the drawing canvas into a [size] square at the canvas origin. */
    fun drawInto(canvas: Canvas, snapshot: DrawingSnapshot, size: Float, color: Int) {
        val bounds = drawingBounds { block -> snapshot.strokes.forEach { block(it.points, it.width) } }
        val side = maxOf(a = bounds.width, b = bounds.height)
        canvas.withSave {
            scale(size / side, size / side)
            translate((side - bounds.width) / 2 - bounds.left, (side - bounds.height) / 2 - bounds.top)
            snapshot.strokes.forEach { drawStroke(canvas = this, points = it.points, width = it.width, ink = color) }
        }
    }

    private fun drawStroke(canvas: Canvas, points: List<StrokePoint>, width: Float, ink: Int = Color.BLACK) {
        if (points.isEmpty()) return
        val paint =
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = ink
                strokeWidth = width
                strokeCap = Paint.Cap.ROUND
                strokeJoin = Paint.Join.ROUND
                style = Paint.Style.STROKE
            }
        if (points.size == 1) {
            paint.style = Paint.Style.FILL
            canvas.drawCircle(points[0].x, points[0].y, width / 2, paint)
        } else {
            val path = Path()
            traceStroke(
                points,
                object : StrokePath {
                    override fun move(x: Float, y: Float) = path.moveTo(x, y)

                    override fun quadratic(cx: Float, cy: Float, x: Float, y: Float) = path.quadTo(cx, cy, x, y)

                    override fun line(x: Float, y: Float) = path.lineTo(x, y)
                },
            )
            canvas.drawPath(path, paint)
        }
    }
}
