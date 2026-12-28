/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui.campaign

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import de.koehlerspeyer.games.kritzelguess.drawing.InkAnchor
import kotlin.math.min

/**
 * The room a scene keeps for one drawing. [x] is its middle and [ground] the ground below it, both as a share of the
 * picture. [width] and [height] are in units. So are [lift], the height of a floor or roof above the ground, and
 * [shift], how far to the right it is: with the [x] and [ground] of a building or an animal, the drawing stays beside
 * it in a picture of any shape.
 */
internal data class SceneSpot(
    val x: Float,
    val ground: Float,
    val width: Float,
    val height: Float,
    val lift: Float = 0f,
    val shift: Float = 0f,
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

/** The ground behind the painted items. */
internal data class SceneLand(
    val peaks: List<ScenePeak>,
    /** Path strings in [LAND_UNITS]. They go on beyond the picture, where only the camera of a phone is. */
    val hill: String,
    val meadow: String,
    /** The road as "x,y,width" with spaces between its points. The width is in units of the scene. */
    val road: String? = null,
)

/**
 * One arrangement of a scene, made for a picture of [design] units. In any other size, positions stretch with the
 * picture while everything in it keeps its proportions, so items only ever move apart and never overlap.
 */
internal data class SceneArrangement(
    val design: Size,
    /** Null inside a house, where a painted wall and floor fill the screen. */
    val land: SceneLand?,
    val items: List<SceneItem>,
    val homes: Map<String, SceneHome>,
    /** Where the robot stands once nothing is left to do. */
    val rest: SceneSpot,
    val secret: SceneSecret? = null,
    /** Somebody who comes only for the surprise. */
    val visitor: SceneItem? = null,
) {
    /** The room for each drawing by the ID of its place, also for the hidden extra. */
    val spots =
        homes.mapValues { (_, home) -> home.drawing } + listOfNotNull(secret).associate { it.placeId to it.room }
}

/** What belongs to one place of a scene. */
internal data class SceneHome(
    /** The room for whatever the player draws here. */
    val drawing: SceneSpot,
    /** The middle of the sign with the stars, below the drawing. */
    val sign: SceneSpot,
    /** Where the robot stands while it waits for this drawing. */
    val guide: SceneSpot,
)

/**
 * Where a picture hides its extra. The [clue] is all that shows of it until the player has drawn it into the [room].
 * Then the spot looks like [found].
 */
internal data class SceneSecret(
    val placeId: String,
    val room: SceneSpot,
    val clue: SceneItem,
    val found: SceneItem?,
    /** Something that swims bobs now and then until it is found. */
    val isBobbing: Boolean = false,
)

/** The wide and the tall arrangement of a stop's scene. */
internal class SceneDesign(private val wide: SceneArrangement, private val tall: SceneArrangement) {
    /** Drawings come out about equally large in both arrangements at the ratio where one takes over from the other. */
    fun arrangementFor(size: Size) = if (size.width > size.height * WIDE_FROM) wide else tall

    companion object {
        /** The width of a picture in relation to its height from which the wide arrangement fits better. */
        const val WIDE_FROM = 1.3f
    }
}

/** Where the drawings are in a scene or on the map. */
internal interface DrawingRooms {
    /** The pixels of one unit. */
    val unit: Float

    /** No line of a drawing gets thinner. */
    val thinnestLine: Dp

    /** The room for the drawing at [placeId], or null for a place that is not in this picture. */
    fun room(placeId: String): Rect?

    fun anchor(placeId: String): InkAnchor
}

/**
 * A scene's arrangement laid out in a picture of [size] pixels. The land fills all of it, and everything else stays in
 * its [free] part, away from the camera.
 */
internal class SceneLayout(
    val arrangement: SceneArrangement,
    val size: Size,
    val free: Rect = Rect(Offset.Zero, size),
) : DrawingRooms {
    override val unit = min(a = free.width / arrangement.design.width, b = free.height / arrangement.design.height)

    override val thinnestLine = 2.2.dp

    fun point(x: Float, y: Float) = Offset(x = free.left + x * free.width, y = free.top + y * free.height)

    override fun room(placeId: String): Rect? = arrangement.spots[placeId]?.let(::room)

    /** The middle of the sign below the drawing at [placeId]. */
    fun sign(placeId: String): Offset? = home(placeId)?.run { room(sign).topLeft }

    /** Where the feet of the robot are while it waits for a drawing at [placeId], or while there is none left. */
    fun guide(placeId: String?): Offset = room(home(placeId)?.guide ?: arrangement.rest).topLeft

    private fun home(placeId: String?) = arrangement.homes[placeId]

    private fun room(spot: SceneSpot): Rect {
        val ground = point(x = spot.x, y = spot.ground)
        val left = ground.x + (spot.shift - spot.width / 2) * unit
        return Rect(
            offset = Offset(x = left, y = ground.y - (spot.lift + spot.height) * unit),
            size = Size(width = spot.width * unit, height = spot.height * unit),
        )
    }

    override fun anchor(placeId: String) = arrangement.spots[placeId]?.anchor ?: InkAnchor.Ground
}

/** The scene of [stopId]. */
internal fun sceneDesign(stopId: String): SceneDesign =
    when (stopId) {
        "farm" -> FarmScene
        "village" -> VillageScene
        "clothes" -> ClothesScene
        "forest" -> ForestScene
        "lake" -> LakeScene
        "castle" -> CastleScene
        else -> error("No scene for $stopId")
    }
