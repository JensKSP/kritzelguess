/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ml

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import androidx.core.graphics.createBitmap
import de.koehlerspeyer.games.kritzelguess.drawing.DrawingSnapshot
import de.koehlerspeyer.games.kritzelguess.drawing.Stroke
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer

internal object SketchInk {
    private const val CHANNEL_MASK = 255
    const val SIDE = 224
    private val means = floatArrayOf(.48145466f, .4578275f, .40821073f)
    private val deviations = floatArrayOf(.26862954f, .26130258f, .27577711f)

    fun pixels(drawing: DrawingSnapshot): FloatBuffer {
        val points = drawing.strokes.flatMap { it.points }
        val left = points.minOf { it.x }
        val top = points.minOf { it.y }
        val width = points.maxOf { it.x } - left
        val height = points.maxOf { it.y } - top
        val scale = SIDE / (maxOf(a = width, b = height, c = 1f) * 1.2f)
        val bitmap = createBitmap(SIDE, SIDE, Bitmap.Config.ARGB_8888)
        try {
            val canvas = Canvas(bitmap)
            canvas.drawColor(Color.WHITE)
            canvas.translate((SIDE - width * scale) / 2f, (SIDE - height * scale) / 2f)
            canvas.scale(scale, scale)
            canvas.translate(-left, -top)
            val brush =
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.BLACK
                    strokeWidth = SIDE * .02f / scale
                    strokeCap = Paint.Cap.ROUND
                    strokeJoin = Paint.Join.ROUND
                }
            drawing.strokes.forEach { drawStroke(canvas, brush, it) }
            return normalized(bitmap)
        } finally {
            bitmap.recycle()
        }
    }

    private fun drawStroke(canvas: Canvas, brush: Paint, stroke: Stroke) {
        val first = stroke.points.firstOrNull() ?: return
        if (stroke.points.size == 1) {
            brush.style = Paint.Style.FILL
            canvas.drawCircle(first.x, first.y, brush.strokeWidth / 2, brush)
        } else {
            val path =
                Path().apply {
                    moveTo(first.x, first.y)
                    stroke.points.drop(1).forEach { lineTo(it.x, it.y) }
                }
            brush.style = Paint.Style.STROKE
            canvas.drawPath(path, brush)
        }
    }

    fun normalized(bitmap: Bitmap): FloatBuffer {
        val colors = IntArray(SIDE * SIDE)
        bitmap.getPixels(colors, 0, SIDE, 0, 0, SIDE, SIDE)
        val result =
            ByteBuffer.allocateDirect(colors.size * 3 * Float.SIZE_BYTES).order(ByteOrder.nativeOrder()).asFloatBuffer()
        for (channel in means.indices) {
            val shift = (2 - channel) * Byte.SIZE_BITS
            for (color in colors) {
                val value = (color ushr shift and CHANNEL_MASK) / CHANNEL_MASK.toFloat()
                result.put((value - means[channel]) / deviations[channel])
            }
        }
        result.rewind()
        return result
    }
}
