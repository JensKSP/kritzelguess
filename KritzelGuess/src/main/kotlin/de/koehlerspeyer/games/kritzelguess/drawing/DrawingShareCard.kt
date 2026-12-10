/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.drawing

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.text.LineBreaker
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.text.TextUtils
import androidx.core.graphics.createBitmap
import androidx.core.graphics.withTranslation

/** The words on a shared drawing: the object, a few result lines and the app name. */
internal data class ShareCardText(val title: String, val lines: List<String>, val brand: String)

internal data class ShareCardStyle(
    val background: Int,
    val sheet: Int,
    val ink: Int,
    val accent: Int,
    val titleFont: Typeface?,
    val bodyFont: Typeface?,
)

/**
 * A square picture of one finished drawing that still makes sense on its own in any chat. It carries no nickname and no
 * metadata, only the drawing, what it was meant to show and how the round went.
 */
internal object DrawingShareCard {
    const val SIZE = 1080
    private const val SHEET_SIZE = 560f
    private const val SHEET_TOP = 36f
    private const val SHEET_PADDING = 28f
    private const val SHEET_RADIUS = 36f
    private const val SHEET_BORDER = 5f
    private const val TEXT_MARGIN = 72
    private const val TITLE_SIZE = 64f
    private const val BODY_SIZE = 40f
    private const val BRAND_SIZE = 36f
    private const val LINE_GAP = 10f
    private const val BRAND_BOTTOM_MARGIN = 36f

    private data class TextStyle(val size: Float, val font: Typeface?, val color: Int, val maxLines: Int)

    fun render(snapshot: DrawingSnapshot, text: ShareCardText, style: ShareCardStyle): Bitmap {
        val bitmap = createBitmap(SIZE, SIZE)
        val canvas = Canvas(bitmap)
        canvas.drawColor(style.background)
        drawSheet(canvas = canvas, snapshot = snapshot, style = style)
        val title = TextStyle(size = TITLE_SIZE, font = style.titleFont, color = style.ink, maxLines = 2)
        val body = TextStyle(size = BODY_SIZE, font = style.bodyFont, color = style.ink, maxLines = 1)
        val lines =
            listOf(layout(text = text.title, style = title)) + text.lines.map { layout(text = it, style = body) }
        val brand =
            layout(
                text = text.brand,
                style = TextStyle(size = BRAND_SIZE, font = style.titleFont, color = style.accent, maxLines = 1),
            )
        val brandTop = SIZE - BRAND_BOTTOM_MARGIN - brand.height
        // Centers the result lines between the drawing and the app name, however many lines a round has.
        val sheetBottom = SHEET_TOP + SHEET_SIZE
        val textHeight = lines.sumOf { it.height } + LINE_GAP * (lines.size - 1)
        var top = (sheetBottom + (brandTop - sheetBottom - textHeight) / 2).coerceAtLeast(sheetBottom + LINE_GAP)
        lines.forEach { top += draw(canvas = canvas, layout = it, top = top) + LINE_GAP }
        draw(canvas = canvas, layout = brand, top = brandTop)
        return bitmap
    }

    private fun drawSheet(canvas: Canvas, snapshot: DrawingSnapshot, style: ShareCardStyle) {
        val left = (SIZE - SHEET_SIZE) / 2f
        val sheet = RectF(left, SHEET_TOP, left + SHEET_SIZE, SHEET_TOP + SHEET_SIZE)
        val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = style.sheet }
        val border =
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = style.ink
                strokeWidth = SHEET_BORDER
                this.style = Paint.Style.STROKE
            }
        canvas.drawRoundRect(sheet, SHEET_RADIUS, SHEET_RADIUS, fill)
        canvas.drawRoundRect(sheet, SHEET_RADIUS, SHEET_RADIUS, border)
        canvas.withTranslation(x = sheet.left + SHEET_PADDING, y = sheet.top + SHEET_PADDING) {
            DrawingBitmapRenderer.drawInto(
                canvas = this,
                snapshot = snapshot,
                size = SHEET_SIZE - 2 * SHEET_PADDING,
                color = style.ink,
            )
        }
    }

    // Centered and wrapped, so long German or French object names still fit.
    private fun layout(text: String, style: TextStyle): StaticLayout {
        val paint =
            TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                textSize = style.size
                typeface = style.font
                color = style.color
            }
        return StaticLayout.Builder.obtain(text, 0, text.length, paint, SIZE - 2 * TEXT_MARGIN)
            .setAlignment(Layout.Alignment.ALIGN_CENTER)
            .setMaxLines(style.maxLines)
            .setEllipsize(TextUtils.TruncateAt.END)
            .setBreakStrategy(LineBreaker.BREAK_STRATEGY_HIGH_QUALITY)
            .setHyphenationFrequency(Layout.HYPHENATION_FREQUENCY_NORMAL)
            .build()
    }

    private fun draw(canvas: Canvas, layout: StaticLayout, top: Float): Float {
        canvas.withTranslation(x = TEXT_MARGIN.toFloat(), y = top) { layout.draw(this) }
        return layout.height.toFloat()
    }
}
