/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess

import android.graphics.Bitmap
import androidx.test.platform.app.InstrumentationRegistry
import de.koehlerspeyer.games.kritzelguess.drawing.DrawingSnapshot
import de.koehlerspeyer.games.kritzelguess.drawing.LOGICAL_SIZE
import de.koehlerspeyer.games.kritzelguess.drawing.Stroke
import de.koehlerspeyer.games.kritzelguess.drawing.StrokePoint
import java.security.MessageDigest
import org.json.JSONObject

/** QA-only explicit geometry provenance. Missing IDs or changed inputs fail instead of substituting a fixture. */
internal object ReferenceFixtures {
    private const val ORIGINAL = "original_vectors"
    private const val RASTER = "source_raster"
    private const val SOURCE_SPAN = 255f
    private const val CHANNEL_MASK = 255
    private const val RGB_CHANNELS = 3

    val manifest: JSONObject by lazy {
        val assets = InstrumentationRegistry.getInstrumentation().context.assets
        // AAPT expands the generated .json.gz source into a compressed APK entry named .json.
        assets
            .open("reference-fixtures.json")
            .bufferedReader()
            .use { JSONObject(it.readText()) }
            .also { require(it.getInt("schema") == 1) }
    }

    /** Null specifically denotes an entry declared as source_raster; it is never an unknown-ID fallback. */
    fun originalSnapshot(target: String, bitmap: Bitmap, brushWidth: Float): DrawingSnapshot? {
        val entry = manifest.getJSONObject("entries").getJSONObject(target)
        check(rgbHash(bitmap) == entry.getString("referenceRgbSha256")) { "Changed reference pixels: $target" }
        return when (entry.getString("kind")) {
            ORIGINAL -> vectors(entry = entry, brushWidth = brushWidth)
            RASTER -> null
            else -> error("Unknown fixture provenance: $target")
        }
    }

    private fun vectors(entry: JSONObject, brushWidth: Float): DrawingSnapshot {
        val source = entry.getJSONArray("strokes")
        val strokes =
            (0 until source.length()).map { index ->
                val line = source.getJSONArray(index)
                val points =
                    (0 until line.length()).map { pointIndex ->
                        val point = line.getJSONArray(pointIndex)
                        StrokePoint(
                            x = point.getDouble(0).toFloat() * LOGICAL_SIZE / SOURCE_SPAN,
                            y = point.getDouble(1).toFloat() * LOGICAL_SIZE / SOURCE_SPAN,
                            timestampMs = 0,
                        )
                    }
                check(points.isNotEmpty())
                Stroke(points = points, width = brushWidth)
            }
        check(strokes.isNotEmpty())
        return DrawingSnapshot(strokes = strokes, revision = 0, editEpoch = 0)
    }

    private fun rgbHash(bitmap: Bitmap): String {
        val colors = IntArray(bitmap.width * bitmap.height)
        bitmap.getPixels(colors, 0, bitmap.width, 0, 0, bitmap.width, bitmap.height)
        val rgb = ByteArray(colors.size * RGB_CHANNELS)
        colors.forEachIndexed { index, color ->
            rgb[index * RGB_CHANNELS] = (color ushr 2 * Byte.SIZE_BITS and CHANNEL_MASK).toByte()
            rgb[index * RGB_CHANNELS + 1] = (color ushr Byte.SIZE_BITS and CHANNEL_MASK).toByte()
            rgb[index * RGB_CHANNELS + 2] = (color and CHANNEL_MASK).toByte()
        }
        return MessageDigest.getInstance("SHA-256").digest(rgb).joinToString("") { "%02x".format(it) }
    }
}
