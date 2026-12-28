/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui.campaign

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.unit.TextUnit
import de.koehlerspeyer.games.kritzelguess.game.campaign.CampaignProgress
import de.koehlerspeyer.games.kritzelguess.game.campaign.CampaignStop
import de.koehlerspeyer.games.kritzelguess.game.campaign.isOpen
import de.koehlerspeyer.games.kritzelguess.ui.DoodleHaze
import de.koehlerspeyer.games.kritzelguess.ui.drawLayer
import kotlin.math.abs

/** Something in the painted land of the map. */
internal sealed interface LandLayer

/** A [painting] that stands on ([x], [y]), in units of the land and may belong to the stop of [stopId]. */
internal data class LandItem(
    val painting: CampaignPainting,
    val x: Float = 0f,
    val y: Float = 0f,
    /** The length of 100 units of the painting. A negative one mirrors it. */
    val size: Float = PAINTING_UNITS,
    /** Half the width of the shadow on the grass, as a share of the size. */
    val shadow: Float = 0f,
    val stopId: String? = null,
    val part: StopPart = StopPart.Place,
) : LandLayer

/** What something at a stop on the map is for. */
internal enum class StopPart {
    /** It belongs to the stop itself, which is pale while it is locked. */
    Place,

    /** Clouds before a locked stop. */
    Veil,
}

/** A stop on the map: the foot of its [sign], where the robot waits, and the [area] that a finger can touch as well. */
internal data class LandStop(
    val sign: Offset,
    val robot: Offset,
    val area: Rect,
    /** Where the sign stands on a phone on its side, whose signs are large next to the land. */
    val flatSign: Offset = sign,
)

/** What the sign of a stop shows. The [letters] of its name have the size that fits the land. */
internal data class StopLook(val stop: CampaignStop, val progress: CampaignProgress, val letters: TextUnit) {
    val isOpen = progress.isOpen(stop)
}

/** The room for a small drawing on the map, standing on ([x], [ground]). */
internal data class LandSpot(val x: Float, val ground: Float, val height: Float) {
    /** Most drawings are a little wider than high. */
    val room
        get() =
            Rect(
                left = x - height * SPOT_RATIO / 2,
                top = ground - height,
                right = x + height * SPOT_RATIO / 2,
                bottom = ground,
            )

    private companion object {
        const val SPOT_RATIO = 1.3f
    }
}

/**
 * The map as one continuous painting. Every screen shows its [window]. The land goes on to both sides as far as from
 * [left] to [right] and below the window, and above it there is only sky.
 */
internal data class JourneyLand(
    val window: Rect,
    val left: Float,
    val right: Float,
    /** Where the sky is brightest. */
    val horizon: Float,
    val layers: List<LandLayer>,
    val stops: Map<String, LandStop>,
    val drawings: Map<String, LandSpot>,
    val robotSize: Float,
    /** The height of the letters on the signs. */
    val letters: Float,
)

/** A [land] on a screen of [size] pixels, whose [free] part has no camera in front of it. */
internal class LandLayout(val land: JourneyLand, val size: Size, val free: Rect) {
    /** The pixels of one unit. */
    val unit =
        maxOf(
            a = minOf(a = free.width / land.window.width, b = free.height / land.window.height),
            // The land must reach both edges of the screen.
            b = 2 * maxOf(a = free.center.x, b = size.width - free.center.x) / (land.right - land.left),
        )

    private val origin =
        Offset(x = free.center.x - land.window.center.x * unit, y = free.bottom - land.window.bottom * unit)

    fun point(x: Float, y: Float) = Offset(x = origin.x + x * unit, y = origin.y + y * unit)

    fun point(place: Offset) = point(x = place.x, y = place.y)

    fun area(area: Rect) = Rect(topLeft = point(area.topLeft), bottomRight = point(area.bottomRight))
}

/** Which stops are open and how far the road is free. */
internal data class LandState(val openStops: Set<String>, val furthestStop: String)

private fun LandState.isLocked(item: LandItem) = item.stopId != null && item.stopId !in openStops

/** The painted land. The wind reaches only the places that the player can visit. */
@Composable
internal fun LandBackground(layout: LandLayout, state: LandState, modifier: Modifier = Modifier) {
    val parts = remember(key1 = layout, key2 = state) { layout.parts(state) }
    LivelyPicture(parts = parts, size = layout.size, isLively = true, modifier = modifier)
}

/** The sky and everything in the land, from the back to the front. */
internal fun LandLayout.parts(state: LandState): List<PicturePart> {
    val sky =
        PicturePart(listOf(Rect(offset = Offset.Zero, size = size))) {
            val bright = point(x = 0f, y = land.horizon).y
            drawRect(Brush.verticalGradient(listOf(SkyTop, SkyFoot), startY = 0f, endY = bright))
        }
    val painted =
        land.layers.flatMap { layer ->
            when (layer) {
                is LandItem -> parts(layer, state)
                is LandRoad -> listOf(PicturePart(layer.areas.map(::area)) { drawRoad(layer, this@parts, state) })
            }
        }
    return listOf(sky) + painted.calmBehindHills(size.width)
}

// What a hill hides in part stands still. Otherwise all the land in front of it would need a sheet of its own.
private fun List<PicturePart>.calmBehindHills(width: Float) = mapIndexed { index, part ->
    val isHidden =
        part.isLively && drop(index + 1).any { it.areas.first().width >= width && !it.isLively && it.touches(part) }
    if (isHidden) PicturePart(areas = part.areas, paint = part.paint) else part
}

private fun LandLayout.parts(item: LandItem, state: LandState): List<PicturePart> {
    val isLocked = state.isLocked(item)
    if (item.part == StopPart.Veil && !isLocked) return emptyList()
    val placed =
        PlacedPainting(
            painting = item.painting,
            ground = point(x = item.x, y = item.y),
            size = abs(item.size) * unit,
            isMirrored = item.size < 0,
        )
    val shadow = if (item.shadow > 0) listOf(shadowPart(placed, item.shadow)) else emptyList()
    val delay = placed.ground.x / size.width * WIND_CROSSES
    val painted = if (isLocked) listOf(placed.asleep(item.part)) else placed.parts(delay)
    return shadow + painted
}

// The [width] is half that of the shadow, as a share of the painting's size.
private fun shadowPart(placed: PlacedPainting, width: Float): PicturePart {
    val half = Size(width = placed.size * width, height = placed.size * width * SHADOW_RATIO)
    val middle = placed.ground + Offset(x = placed.size * SHADOW_SHIFT, y = 0f)
    val area = Rect(offset = middle - Offset(x = half.width, y = half.height), size = half * 2f)
    return PicturePart(listOf(area)) { drawOval(color = Shadow, topLeft = area.topLeft, size = area.size) }
}

// A place that nobody can visit yet is pale and still. The clouds before it are not pale.
private fun PlacedPainting.asleep(part: StopPart) =
    PicturePart(listOf(onScreen(painting.bounds))) {
        paint(
            painting = painting,
            ground = ground,
            size = this@asleep.size,
            isMirrored = isMirrored,
            haze = if (part == StopPart.Place) Haze else DoodleHaze(),
        )
    }

// The road is trodden as far as the player has come.
private fun DrawScope.drawRoad(road: LandRoad, layout: LandLayout, state: LandState) {
    val origin = layout.point(Offset.Zero)
    translate(left = origin.x, top = origin.y) {
        scale(layout.unit, pivot = Offset.Zero) {
            road.layers(furthest = state.furthestStop).forEach { drawLayer(it) }
        }
    }
}

internal val SkyTop = Color(0xFFA9D3F0)
internal val SkyFoot = Color(0xFFEEF7FB)
private val Shadow = Color(0x595E7F41)
private const val SHADOW_RATIO = .16f
private const val SHADOW_SHIFT = .04f

// What is locked fades like something far away. It stays opaque, so nothing behind it shines through.
private val Haze = DoodleHaze(color = Color(0xFFDEEAEE), share = .47f)
