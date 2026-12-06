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
import android.graphics.Rect
import android.graphics.RectF
import androidx.core.graphics.createBitmap
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.ceil
import kotlin.math.max

private const val RED_LUMINANCE_WEIGHT = .299f
private const val GREEN_LUMINANCE_WEIGHT = .587f
private const val BLUE_LUMINANCE_WEIGHT = .114f

internal sealed interface PreprocessedDrawing {
    data object Empty : PreprocessedDrawing

    data class Tensor(val buffer: ByteBuffer) : PreprocessedDrawing
}

/** Grayscale threshold 250 includes light antialiased ink. Out-of-canvas padding stays white. */
internal class DrawingPreprocessor(private val spec: ModelSpec = ModelSpec()) {
    private val pixels = IntArray(spec.width * spec.height)
    private val buffer = ByteBuffer.allocateDirect(pixels.size * 4).order(ByteOrder.nativeOrder())

    fun preprocess(source: Bitmap): PreprocessedDrawing {
        val bounds = inkBounds(source) ?: return PreprocessedDrawing.Empty
        val contentSide = max(a = bounds.width(), b = bounds.height())
        val padding = max(a = 1, b = ceil(contentSide * spec.paddingFraction).toInt())
        val side = contentSide + 2 * padding
        val centerX = (bounds.left + bounds.right) / 2f
        val centerY = (bounds.top + bounds.bottom) / 2f
        val left = centerX - side / 2f
        val top = centerY - side / 2f
        val normalized = createBitmap(width = spec.width, height = spec.height, config = Bitmap.Config.ARGB_8888)
        try {
            val canvas = Canvas(normalized)
            canvas.drawColor(Color.WHITE)
            if (spec.isNormalizedToInkBounds) {
                val scaleX = spec.width.toFloat() / side
                val scaleY = spec.height.toFloat() / side
                // The whole source is transformed into a square viewport. Never clamp crop
                // bounds to the source: doing so would stretch edge-touching drawings.
                canvas.drawBitmap(
                    source,
                    null,
                    RectF(
                        -left * scaleX,
                        -top * scaleY,
                        (source.width - left) * scaleX,
                        (source.height - top) * scaleY,
                    ),
                    Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG),
                )
            } else {
                canvas.drawBitmap(
                    source,
                    null,
                    RectF(0f, 0f, spec.width.toFloat(), spec.height.toFloat()),
                    Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG),
                )
            }
            normalized.getPixels(pixels, 0, spec.width, 0, 0, spec.width, spec.height)
            buffer.clear()
            pixels.forEach { color ->
                val gray = grayscale(color) / 255f
                val intensity = if (spec.isInverted) 1f - gray else gray
                buffer.putFloat(
                    spec.inputMin +
                        intensity.coerceIn(minimumValue = 0f, maximumValue = 1f) * (spec.inputMax - spec.inputMin),
                )
            }
            buffer.rewind()
            return PreprocessedDrawing.Tensor(buffer)
        } finally {
            normalized.recycle()
        }
    }

    private fun inkBounds(bitmap: Bitmap): Rect? {
        val row = IntArray(bitmap.width)
        var left = bitmap.width
        var right = -1
        var top = bitmap.height
        var bottom = -1
        for (y in 0 until bitmap.height) {
            bitmap.getPixels(row, 0, bitmap.width, 0, y, bitmap.width, 1)
            row.forEachIndexed { x, color ->
                if (grayscale(color) < spec.inkThreshold) {
                    left = minOf(a = left, b = x)
                    right = maxOf(a = right, b = x)
                    top = minOf(a = top, b = y)
                    bottom = maxOf(a = bottom, b = y)
                }
            }
        }
        return if (right < left) null else Rect(left, top, right + 1, bottom + 1)
    }

    private fun grayscale(color: Int): Float =
        RED_LUMINANCE_WEIGHT * Color.red(color) +
            GREEN_LUMINANCE_WEIGHT * Color.green(color) +
            BLUE_LUMINANCE_WEIGHT * Color.blue(color)
}
