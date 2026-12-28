/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui.campaign

import android.content.res.AssetManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import de.koehlerspeyer.games.kritzelguess.ui.theme.Butter
import de.koehlerspeyer.games.kritzelguess.ui.theme.Geranienrot
import de.koehlerspeyer.games.kritzelguess.ui.theme.Holzbraun
import java.io.FileNotFoundException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** The outline of [promptId], or null until it has been traced off the main thread. */
@Composable
internal fun rememberPromptOutline(promptId: String): PromptOutline? {
    val assets = LocalContext.current.assets
    // A new prompt starts with its own state, so the previous shape never shows under the new word.
    var outline by remember(promptId) { mutableStateOf(outlines[promptId]) }
    LaunchedEffect(promptId, assets) { outline = loadPromptOutline(assets = assets, promptId = promptId) }
    return outline
}

internal suspend fun loadPromptOutline(
    assets: AssetManager,
    promptId: String,
    dispatcher: CoroutineDispatcher = Dispatchers.Default,
): PromptOutline? =
    outlines[promptId]
        ?: withContext(dispatcher) {
            try {
                val example = assets.open("references/$promptId.png").use { BitmapFactory.decodeStream(it) }
                example.trace(promptId)?.also { outlines.put(promptId, it) }
            } catch (_: FileNotFoundException) {
                null
            }
        }

/**
 * Draws the shape of what is missing. The dashes are brown because only the player's own lines are dark. The
 * highlighted shape differs by its thick unbroken edge as well, not just by its colour.
 */
internal fun DrawScope.drawGap(outline: PromptOutline, room: Rect, unit: Float, isHighlighted: Boolean = false) {
    val line = unit * if (isHighlighted) HIGHLIGHT_LINE else GAP_LINE
    val dashes = PathEffect.dashPathEffect(floatArrayOf(DASH * unit, DASH_SPACE * unit)).takeUnless { isHighlighted }
    val color = if (isHighlighted) Geranienrot else Holzbraun
    val shape = outline.fit(room.deflate(line / 2))
    if (isHighlighted) GLOW.forEach { drawPath(shape, Glow, style = roundPen(it * unit)) }
    drawPath(shape, if (isHighlighted) HighlightFill else Butter)
    drawPath(
        path = shape,
        color = color,
        style = Stroke(width = line, cap = StrokeCap.Round, join = StrokeJoin.Round, pathEffect = dashes),
    )
}

private fun Bitmap.trace(promptId: String): PromptOutline? {
    val pixels = IntArray(width * height)
    getPixels(pixels, 0, width, 0, 0, width, height)
    return traceExample(promptId = promptId, side = maxOf(a = width, b = height)) { x, y ->
        x < width && y < height && pixels[y * width + x] and CHANNEL_MASK < INK_THRESHOLD
    }
}

// This keeps the shapes of a scene and the choices at its places.
private val outlines = LruCache<String, PromptOutline>(32)

// Three wide strokes on top of each other fade out to the edge.
private val Glow = Color(0x66FFF8CD)
private val HighlightFill = Color(0xFFFFEFA8)
private const val CHANNEL_MASK = 0xFF
private const val INK_THRESHOLD = 128

// In units of the scene, where a small phone shows one unit as one dp.
private const val GAP_LINE = 1.6f
private const val HIGHLIGHT_LINE = 3.2f
private val GLOW = listOf(26f, 19f, 12f)
private const val DASH = 6f
private const val DASH_SPACE = 5f
