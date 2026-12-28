/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui.campaign

import androidx.compose.ui.graphics.Color
import de.koehlerspeyer.games.kritzelguess.ui.DoodleLayer
import de.koehlerspeyer.games.kritzelguess.ui.theme.Holzbraun
import de.koehlerspeyer.games.kritzelguess.ui.theme.RautenWeiss

// The words in which both maps are written.

/** The same [painting] at each of the [places], written as "x,y,size". A negative size mirrors it. */
internal fun stand(painting: CampaignPainting, places: String, shadow: Float = 0f) =
    places.split(" ").map { place ->
        val (x, y, size) = place.split(",").map { it.toFloat() }
        LandItem(painting = painting, x = x, y = y, size = size, shadow = shadow)
    }

/** Hills, meadows and water, painted straight in the units of the land. */
internal fun ground(vararg shapes: Pair<Color, String>) =
    LandItem(CampaignPainting(shapes.map { (color, path) -> area(path, color) }))

/** Small waves on the water. */
internal fun ripples(path: String, width: Float) =
    LandItem(
        CampaignPainting(
            layers = emptyList(),
            lively = listOf(lapping(listOf(line(path, width = width, color = WaterLines)), way = 2.5f)),
        ),
    )

/** Everything in [parts] belongs to the stop of [stopId]. */
internal fun placeOf(stopId: String, vararg parts: List<LandItem>) = parts.flatMap { part ->
    part.map { it.copy(stopId = stopId) }
}

/** The clouds before each place while nobody can go there, as "x,y,width". */
internal fun veils(vararg banks: Pair<String, String>) = banks.flatMap { (stopId, places) ->
    stand(CloudBank, places).map { it.copy(stopId = stopId, part = StopPart.Veil) }
}

/** Mountains with a dark side and snow on top, as "x,top,half width at the [foot]". */
internal fun mountains(peaks: String, foot: Float) =
    LandItem(
        CampaignPainting(
            peaks.split(" ").flatMap { peak ->
                val (x, top, half) = peak.split(",").map { it.toFloat() }
                mountain(x = x, top = top, half = half, height = foot - top)
            },
        ),
    )

private fun mountain(x: Float, top: Float, half: Float, height: Float): List<DoodleLayer> {
    // Corners as shares of half the width and of the height.
    fun slope(corners: String) =
        corners.split(" ").joinToString(separator = " L", prefix = "M$x,$top L", postfix = " Z") { corner ->
            val (across, down) = corner.split(",").map { it.toFloat() }
            "${x + across * half},${top + down * height}"
        }
    return listOf(
        area(slope("1,1 -1,1"), Mountain),
        area(slope("1,1 .1,1 .16,.45 -.02,.27"), MountainShade),
        area(slope(".25,.25 .1,.19 .01,.28 -.09,.18 -.24,.24"), RautenWeiss),
    )
}

internal val Mountain = Color(0xFFA9C0D6)
internal val MountainShade = Color(0xFF9AB3CB)
internal val FarMountains = Color(0xFFC9DAE8)

// From far away to the front, the grass turns from yellow to green. Each hill has a sunny edge.
internal val FarGrass = Color(0xFFC6DBA6)
internal val FarGrassEdge = Color(0xFFD4E5B7)
internal val MiddleGrass = Color(0xFFB4CF8B)
internal val MiddleGrassEdge = Color(0xFFC3DA9E)
internal val GreenGrass = Color(0xFFACC981)
internal val GreenGrassEdge = Color(0xFFBBD492)
internal val NearGrass = Color(0xFFA7C47C)
internal val NearGrassEdge = Color(0xFFB7D08E)
internal val FrontGrass = Color(0xFF93B469)
internal val CastleHill = Color(0xFF9DBB72)
internal val CastleHillShade = Color(0xFF8FAE65)
internal val WheatField = Color(0xFFE9CC78)
internal val WheatRows = Color(0xFFD9B85C)
private val WaterLines = Color(0xFF6FB2D9)

// The houses of the village, whose walls have the colours of a paint box.
internal val YellowWall = Color(0xFFF6E3A0)
internal val RoseCottage by lazy {
    cottage(wall = Color(0xFFF2CDB9), roof = Holzbraun, joints = Color(0xFF653B23))
}
internal val BlueCottage by lazy { cottage(wall = Color(0xFFD3E3EE), roof = RoofRed, joints = RoofShade) }

// The stops of the journey, by their IDs.
internal const val FARM = "farm"
internal const val VILLAGE = "village"
internal const val CLOTHES = "clothes"
internal const val FOREST = "forest"
internal const val LAKE = "lake"
internal const val CASTLE = "castle"
