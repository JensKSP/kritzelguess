/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui.campaign

import android.animation.ValueAnimator
import androidx.compose.animation.core.withInfiniteAnimationFrameMillis
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.roundToIntRect
import androidx.compose.ui.unit.toSize
import de.koehlerspeyer.games.kritzelguess.ui.drawLayer
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive

/** One part of a painted picture. Its [areas] are all the pixels that it ever touches. */
internal class PicturePart(
    val areas: List<Rect>,
    val isLively: Boolean = false,
    val paint: DrawScope.(seconds: Float) -> Unit,
) {
    fun touches(other: PicturePart) = areas.any { area -> other.areas.any(area::overlaps) }
}

/** A painting in its place on the screen, with 100 of its units as [size] pixels. */
internal class PlacedPainting(
    val painting: CampaignPainting,
    val ground: Offset,
    val size: Float,
    val isMirrored: Boolean = false,
) {
    /**
     * What stands still and then what moves. The wind comes from the left, so it gets here [delay] seconds later than
     * to the edge of the picture.
     */
    fun parts(delay: Float): List<PicturePart> =
        listOfNotNull(
            if (painting.layers.isEmpty()) {
                null
            } else {
                PicturePart(listOf(onScreen(painting.layers.bounds()))) {
                    inPainting(this@PlacedPainting) { painting.layers.forEach { drawLayer(it) } }
                }
            },
        ) +
            painting.lively.map { part ->
                PicturePart(areas = listOf(onScreen(part.room)), isLively = true) { seconds ->
                    inPainting(this@PlacedPainting) { part.draw(this, seconds - delay) }
                }
            }

    /** Where an [area] of the painting is on the screen. */
    fun onScreen(area: Rect): Rect {
        val unit = size / PAINTING_UNITS
        val left = if (isMirrored) -area.right else area.left
        return Rect(offset = ground + Offset(x = left, y = area.top) * unit, size = area.size * unit)
    }
}

/**
 * Splits a picture into sheets that lie on top of each other, by turns one that stands still and one that moves. No
 * part gets in front of another one that belongs before it.
 */
internal fun List<PicturePart>.sheets(): List<List<PicturePart>> {
    val levels = mutableListOf<Int>()
    forEachIndexed { index, part ->
        val covered =
            levels.indices
                .filter { this[it].touches(part) }
                .maxOfOrNull {
                    if (this[it].isLively == part.isLively) levels[it] else levels[it] + 1
                }
        levels += maxOf(a = covered ?: 0, b = if (part.isLively) 1 else 0)
    }
    return (0..(levels.maxOrNull() ?: 0)).map { level -> filterIndexed { index, _ -> levels[index] == level } }
}

/** The part of a [picture] that this sheet covers. */
internal fun List<PicturePart>.area(picture: Size): IntRect {
    val painted = flatMap { it.areas }.reduceOrNull(Rect::union) ?: Rect.Zero
    // Whole pixels must not cut off a soft edge.
    return painted.inflate(1f).intersect(Rect(offset = Offset.Zero, size = picture)).roundToIntRect()
}

/**
 * A painted picture of [size] pixels. What stands still is painted once and then only copied to the screen, however
 * often something else moves. Nothing moves in a picture that is not [isLively], and where the player has turned
 * animations off.
 */
@Composable
internal fun LivelyPicture(parts: List<PicturePart>, size: Size, isLively: Boolean, modifier: Modifier = Modifier) {
    val isMoving = isLively && ValueAnimator.areAnimatorsEnabled()
    val sheets = remember(key1 = parts, key2 = isMoving) { if (isMoving) parts.sheets() else listOf(parts) }
    val seconds = if (isMoving) rememberWind() else null
    Box(modifier, contentAlignment = AbsoluteAlignment.TopLeft) {
        sheets.forEachIndexed { level, sheet ->
            if (level % 2 == 0) {
                StillSheet(sheet, size)
            } else {
                Spacer(
                    Modifier.fillMaxSize()
                        .graphicsLayer {}
                        .drawBehind {
                            sheet.forEach { it.paint(this, seconds?.value ?: 0f) }
                        },
                )
            }
        }
    }
}

// Its layer is only as large as what it shows.
@Composable
private fun StillSheet(sheet: List<PicturePart>, picture: Size) {
    val area = remember(sheet, picture) { sheet.area(picture) }
    if (area.isEmpty) return
    val room = with(LocalDensity.current) { area.size.toSize().toDpSize() }
    Spacer(
        Modifier.absoluteOffset { area.topLeft }
            .requiredSize(room)
            .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
            .drawBehind {
                translate(left = -area.left.toFloat(), top = -area.top.toFloat()) {
                    sheet.forEach { it.paint(this, 0f) }
                }
            },
    )
}

// The time for everything that moves. Slow movements need no more than about thirty pictures in a second.
@Composable
private fun rememberWind(): State<Float> {
    val seconds = remember { mutableFloatStateOf(0f) }
    LaunchedEffect(seconds) {
        val start = withInfiniteAnimationFrameMillis { it }
        while (isActive) {
            withInfiniteAnimationFrameMillis { seconds.floatValue = (it - start) / MILLIS }
            delay(REST_MS)
        }
    }
    return seconds
}

/** How many seconds the wind takes from the left edge of a picture to the right one. */
internal const val WIND_CROSSES = 3f
private const val MILLIS = 1_000f
private const val REST_MS = 20L
