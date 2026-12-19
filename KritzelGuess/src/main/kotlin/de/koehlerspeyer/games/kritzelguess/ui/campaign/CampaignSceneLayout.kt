/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui.campaign

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import de.koehlerspeyer.games.kritzelguess.drawing.InkAnchor
import kotlin.math.min

/**
 * The room a scene keeps for one drawing. [x] is its middle and [ground] its lower edge, both as a share of the
 * picture. [width] and [height] are in units.
 */
internal data class SceneSpot(
    val x: Float,
    val ground: Float,
    val width: Float,
    val height: Float,
    val anchor: InkAnchor = InkAnchor.Ground,
)

/** A [painting] in the scenery. Its position is a share of the picture, its [size] is in units. */
internal data class SceneItem(
    val painting: CampaignPainting,
    val x: Float,
    val ground: Float,
    val size: Float,
    val isMirrored: Boolean = false,
)

/** A mountain with its [top] and half its [width] at the foot, as a share of the picture. */
internal data class ScenePeak(val x: Float, val top: Float, val width: Float)

/** The land of a scene is described as a picture of 1000 by 1000 that is stretched to fit. */
internal const val LAND_UNITS = 1000f

/** The ground behind the painted items, as path strings in [LAND_UNITS]. */
internal data class SceneLand(
    val sun: SceneItem,
    val peaks: List<ScenePeak>,
    val hill: String,
    val meadow: String,
    val path: String,
)

/**
 * One arrangement of a scene, made for a picture of [design] units. In any other size, positions stretch with the
 * picture while everything in it keeps its proportions, so items only ever move apart and never overlap.
 */
internal data class SceneArrangement(
    val design: Size,
    val land: SceneLand,
    val items: List<SceneItem>,
    /** The room for each drawing by the ID of its place. */
    val spots: Map<String, SceneSpot>,
)

/** The wide and the tall arrangement of a stop's scene. */
internal class SceneDesign(private val wide: SceneArrangement, private val tall: SceneArrangement) {
    /** Drawings come out about equally large in both arrangements at the ratio where one takes over from the other. */
    fun arrangementFor(size: Size) = if (size.width > size.height * WIDE_FROM) wide else tall

    private companion object {
        const val WIDE_FROM = 1.3f
    }
}

/** A scene's arrangement laid out in a picture of [size] pixels. */
internal class SceneLayout(val arrangement: SceneArrangement, val size: Size) {
    /** The pixels of one unit. */
    val unit = min(a = size.width / arrangement.design.width, b = size.height / arrangement.design.height)

    fun point(x: Float, y: Float) = Offset(x = x * size.width, y = y * size.height)

    /** The room for the drawing at [placeId], or null for a place that this scene does not know. */
    fun room(placeId: String): Rect? =
        arrangement.spots[placeId]?.let { spot ->
            val ground = point(x = spot.x, y = spot.ground)
            val width = spot.width * unit
            Rect(
                offset = Offset(x = ground.x - width / 2, y = ground.y - spot.height * unit),
                size = Size(width = width, height = spot.height * unit),
            )
        }

    fun anchor(placeId: String) = arrangement.spots[placeId]?.anchor ?: InkAnchor.Ground

    /** The [room] of a place, widened to at least [minimum] pixels for fingers and kept inside the picture. */
    fun touchArea(room: Rect, minimum: Float): Rect {
        val width = maxOf(a = room.width, b = minimum)
        val height = maxOf(a = room.height, b = minimum)
        return Rect(
            offset =
                Offset(
                    // A picture smaller than the minimum keeps the area at its edge.
                    x = (room.center.x - width / 2).coerceAtMost(size.width - width).coerceAtLeast(0f),
                    y = (room.center.y - height / 2).coerceAtMost(size.height - height).coerceAtLeast(0f),
                ),
            size = Size(width = width, height = height),
        )
    }
}

/** The scene of [stopId], or null for a stop that is only a picture on the map so far. */
internal fun sceneDesign(stopId: String): SceneDesign? = if (stopId == "farm") FarmScene else null
