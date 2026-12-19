/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui.campaign

import androidx.compose.foundation.layout.Spacer
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.PathParser
import de.koehlerspeyer.games.kritzelguess.ui.polygon
import de.koehlerspeyer.games.kritzelguess.ui.theme.RautenWeiss

/**
 * The painted part of a scene. It keeps its own offscreen layer, so it is painted once for each size and then only
 * copied to the screen, however often a drawing or a highlight above it changes. [usedDaylight] is the part of the day
 * that is over.
 */
@Composable
internal fun SceneBackground(layout: SceneLayout, usedDaylight: Float, modifier: Modifier = Modifier) {
    val light = remember(usedDaylight) { SceneLight(usedDaylight) }
    Spacer(
        modifier
            .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
            .drawBehind {
                drawLand(layout, light)
                layout.arrangement.items.forEach { drawItem(it, layout) }
                with(light) {
                    drawTint()
                    if (isNight) drawNightSky(layout.unit)
                }
            },
    )
}

private fun DrawScope.drawItem(item: SceneItem, layout: SceneLayout) =
    paint(
        painting = item.painting,
        ground = layout.point(x = item.x, y = item.ground),
        size = item.size * layout.unit,
        isMirrored = item.isMirrored,
    )

private fun DrawScope.drawLand(layout: SceneLayout, light: SceneLight) {
    val land = layout.arrangement.land
    drawRect(light.sky)
    if (!light.isNight) drawItem(land.sun.copy(ground = light.sunGround(land.sun.ground)), layout)
    land.peaks.forEachIndexed { index, peak ->
        drawPath(slope(peak, layout, MOUNTAIN), if (index % 2 == 0) NearMountain else FarMountain)
    }
    land.peaks.forEach { drawPath(slope(it, layout, SNOW), RautenWeiss) }
    scale(scaleX = size.width / LAND_UNITS, scaleY = size.height / LAND_UNITS, pivot = Offset.Zero) {
        listOf(land.hill to Hill, land.meadow to Meadow, land.path to Trail).forEach { (path, color) ->
            drawPath(PathParser().parsePathString(path).toPath(), color)
        }
    }
}

// Follows the mountain's two slopes. The points are shares of its half width and of its height.
private fun slope(peak: ScenePeak, layout: SceneLayout, points: List<Offset>) =
    polygon(
        points.map { layout.point(x = peak.x + it.x * peak.width, y = peak.top + it.y * (MOUNTAIN_FOOT - peak.top)) },
    )

private val MOUNTAIN = listOf(Offset(x = 0f, y = 0f), Offset(x = 1f, y = 1f), Offset(x = -1f, y = 1f))
private val SNOW =
    listOf(
        Offset(x = 0f, y = 0f),
        Offset(x = .2f, y = .2f),
        Offset(x = .06f, y = .16f),
        Offset(x = -.01f, y = .23f),
        Offset(x = -.08f, y = .17f),
        Offset(x = -.22f, y = .22f),
    )

private const val MOUNTAIN_FOOT = .5f

private val NearMountain = Color(0xFFA9C0D6)
private val FarMountain = Color(0xFFB4C8DB)
private val Hill = Color(0xFFB7CF90)
private val Meadow = Color(0xFFA7C47C)
private val Trail = Color(0xFFEBD9AE)
