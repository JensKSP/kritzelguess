/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.koehlerspeyer.games.kritzelguess.drawing.DrawingBitmapRenderer
import de.koehlerspeyer.games.kritzelguess.drawing.DrawingDocument
import de.koehlerspeyer.games.kritzelguess.ml.DrawingPreprocessor
import de.koehlerspeyer.games.kritzelguess.ml.ModelSpec
import de.koehlerspeyer.games.kritzelguess.ml.PreprocessedDrawing
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class PreprocessingTest {
    private fun bitmap(draw: (Canvas, Paint) -> Unit = { _, _ -> }): Bitmap {
        val bitmap = Bitmap.createBitmap(128, 128, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(Color.WHITE)
        val paint = Paint().apply { color = Color.BLACK }
        draw(canvas, paint)
        return bitmap
    }

    private fun values(bitmap: Bitmap, spec: ModelSpec = ModelSpec()): FloatArray {
        val result = DrawingPreprocessor(spec).preprocess(bitmap) as PreprocessedDrawing.Tensor
        assertEquals(0, result.buffer.position())
        assertTrue(result.buffer.isDirect)
        return FloatArray(spec.width * spec.height).also { result.buffer.asFloatBuffer().get(it) }
    }

    @Test
    fun blankTapPolarityAndDimensions() {
        val blank = bitmap()
        assertEquals(PreprocessedDrawing.Empty, DrawingPreprocessor().preprocess(blank))
        blank.recycle()
        val tap = bitmap { canvas, paint -> canvas.drawCircle(64f, 64f, 4f, paint) }
        val normal = values(tap)
        assertTrue(normal.all { it in 0f..1f })
        assertTrue(normal.max() > .9f)
        assertEquals(0f, normal.first(), .01f)
        val inverted = values(tap, ModelSpec(isInverted = false))
        normal.indices.forEach { assertEquals(1f, normal[it] + inverted[it], .0001f) }
        assertEquals(4096, values(tap, ModelSpec(64, 64)).size)
        tap.recycle()
    }

    @Test
    fun paddingPreservesAspectRatio() {
        val wide = bitmap { c, p -> c.drawRect(0f, 0f, 120f, 12f, p) }
        val tall = bitmap { c, p -> c.drawRect(0f, 0f, 12f, 120f, p) }
        val w = values(wide)
        val t = values(tall)
        assertTrue(w.take(28).all { it == 0f })
        assertTrue(w.indices.filter { it % 28 == 0 }.all { w[it] == 0f })
        for (y in 0 until 28) for (x in 0 until 28) assertEquals(w[y * 28 + x], t[x * 28 + y], .05f)
        val occupiedRows = (0 until 28).count { y -> (0 until 28).any { x -> w[y * 28 + x] > .5 } }
        assertTrue(occupiedRows in 1..5)
        wide.recycle()
        tall.recycle()
    }

    @Test
    fun asymmetricPixelsPreserved() {
        val source = bitmap { c, p ->
            c.drawRect(20f, 20f, 30f, 100f, p)
            c.drawRect(20f, 90f, 100f, 100f, p)
        }
        val data = values(source)
        fun sum(xRange: IntRange, yRange: IntRange) = yRange.sumOf { y ->
            xRange.sumOf { x -> data[y * 28 + x].toDouble() }
        }
        assertTrue(sum(0..13, 0..13) > sum(xRange = 14..27, yRange = 0..13))
        assertTrue(sum(14..27, 14..27) > sum(xRange = 14..27, yRange = 0..13))
        source.recycle()
    }

    @Test
    fun strokeRenderingDeterministic() {
        val doc = DrawingDocument()
        doc.begin(0f, 0f, 0)
        doc.append(x = 300f, y = 800f, time = 1)
        doc.append(x = 1024f, y = 0f, time = 2)
        doc.finish()
        val a = DrawingBitmapRenderer.render(doc.snapshot())
        val b = DrawingBitmapRenderer.render(doc.snapshot())
        assertEquals(512, a.width)
        assertEquals(512, a.height)
        assertTrue(a.sameAs(b))
        assertTrue((0..15).any { y -> (0..15).any { x -> Color.red(a.getPixel(x, y)) < 100 } })
        a.recycle()
        b.recycle()
    }

    @Test
    fun wideViewportKeepsInk() {
        val doc = DrawingDocument()
        // A circle beyond the original square must survive the fixed-resolution renderer.
        doc.begin(x = -600f, y = 512f, time = 0)
        for (i in 1..40) {
            val angle = i * 2 * Math.PI / 40
            doc.append(
                x = (-700 + 100 * cos(angle)).toFloat(),
                y = (512 + 100 * sin(angle)).toFloat(),
                time = i.toLong(),
            )
        }
        doc.finish()
        val rendered = DrawingBitmapRenderer.render(doc.snapshot())
        var minX = 512
        var maxX = -1
        var minY = 512
        var maxY = -1
        for (y in 0 until 512) for (x in 0 until 512) {
            if (Color.red(rendered.getPixel(x, y)) < 128) {
                minX = minOf(a = minX, b = x)
                maxX = maxOf(a = maxX, b = x)
                minY = minOf(a = minY, b = y)
                maxY = maxOf(a = maxY, b = y)
            }
        }
        assertTrue(maxX > minX)
        assertTrue(abs(maxX - minX - (maxY - minY)) <= 2)
        assertTrue(DrawingPreprocessor().preprocess(rendered) is PreprocessedDrawing.Tensor)
        rendered.recycle()
    }
}
