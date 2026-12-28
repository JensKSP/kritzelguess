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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Matrix
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.vector.PathParser
import de.koehlerspeyer.games.kritzelguess.ui.polygon
import de.koehlerspeyer.games.kritzelguess.ui.theme.RautenWeiss

/** The painted part of a scene, with a little wind while it is [isLively]. */
@Composable
internal fun SceneBackground(layout: SceneLayout, isLively: Boolean, modifier: Modifier = Modifier) {
    val parts = remember(layout) { layout.parts() }
    LivelyPicture(parts = parts, size = layout.size, isLively = isLively, modifier = modifier)
}

/** The land and everything that stands in it, from the back to the front. */
internal fun SceneLayout.parts(): List<PicturePart> {
    val ground =
        arrangement.land?.let { land ->
            PicturePart(listOf(Rect(offset = Offset.Zero, size = size))) { drawLand(land, this@parts) }
        }
    val items =
        arrangement.items.flatMap { item ->
            PlacedPainting(
                    painting = item.painting,
                    ground = point(x = item.x, y = item.ground),
                    size = item.size * unit,
                    isMirrored = item.isMirrored,
                )
                .parts(delay = item.x * WIND_CROSSES)
        }
    return listOfNotNull(ground) + items
}

/** Draws one painting of the scenery. */
internal fun DrawScope.drawItem(item: SceneItem, layout: SceneLayout) =
    paint(
        painting = item.painting,
        ground = layout.point(x = item.x, y = item.ground),
        size = item.size * layout.unit,
        isMirrored = item.isMirrored,
    )

private fun DrawScope.drawLand(land: SceneLand, layout: SceneLayout) {
    val foot = layout.point(x = 0f, y = MOUNTAIN_FOOT).y
    drawRect(Brush.verticalGradient(listOf(SkyTop, SkyFoot), startY = 0f, endY = foot))
    land.peaks.forEach { peak ->
        drawPath(slope(peak, layout, MOUNTAIN), Mountain)
        drawPath(slope(peak, layout, SHADE), MountainShade)
        drawPath(slope(peak, layout, SNOW), RautenWeiss)
    }
    drawHill(land.hill, layout, FarGrassEdge to FarGrass)
    drawHill(land.meadow, layout, NearGrassEdge to NearGrass)
    land.road?.let { drawRoad(it, layout) }
}

// A hill has a sunny edge.
private fun DrawScope.drawHill(path: String, layout: SceneLayout, colors: Pair<Color, Color>) {
    val free = layout.free
    val hill = PathParser().parsePathString(path).toPath()
    hill.transform(
        Matrix().apply {
            translate(x = free.left, y = free.top)
            scale(x = free.width / LAND_UNITS, y = free.height / LAND_UNITS)
        },
    )
    drawPath(hill, colors.first)
    translate(top = HILL_EDGE * layout.unit) { drawPath(hill, colors.second) }
}

private fun DrawScope.drawRoad(points: String, layout: SceneLayout) {
    val way =
        wayPoints(points)
            .map { point ->
                val middle = layout.point(x = point.x / LAND_UNITS, y = point.y / LAND_UNITS)
                WayPoint(x = middle.x, y = middle.y, width = point.width * layout.unit)
            }
            .smooth()
    drawPath(way.ribbon(grow = layout.unit * ROAD_EDGE), RoadEdge)
    drawPath(way.ribbon(), QuietTrail)
}

// Follows the mountain's two slopes. The points are shares of its half width and of its height.
private fun slope(peak: ScenePeak, layout: SceneLayout, points: List<Offset>) =
    polygon(
        points.map { layout.point(x = peak.x + it.x * peak.width, y = peak.top + it.y * (MOUNTAIN_FOOT - peak.top)) },
    )

private val MOUNTAIN = listOf(Offset(x = 0f, y = 0f), Offset(x = 1f, y = 1f), Offset(x = -1f, y = 1f))
private val SHADE =
    listOf(
        Offset(x = 0f, y = 0f),
        Offset(x = 1f, y = 1f),
        Offset(x = .1f, y = 1f),
        Offset(x = .16f, y = .45f),
        Offset(x = -.02f, y = .27f),
    )
private val SNOW =
    listOf(
        Offset(x = 0f, y = 0f),
        Offset(x = .25f, y = .25f),
        Offset(x = .1f, y = .19f),
        Offset(x = .01f, y = .28f),
        Offset(x = -.09f, y = .18f),
        Offset(x = -.24f, y = .24f),
    )

private const val MOUNTAIN_FOOT = .5f
private const val HILL_EDGE = 9f
