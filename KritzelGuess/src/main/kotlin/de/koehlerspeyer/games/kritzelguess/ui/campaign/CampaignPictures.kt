/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui.campaign

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import de.koehlerspeyer.games.kritzelguess.ui.theme.Holzbraun
import kotlin.math.min

/** A stop's topic on the map, painted from a few items that stand side by side. Positions are in painting units. */
internal class TopicPicture(private val items: List<TopicItem>) {
    private val bounds: Rect by lazy { items.map { it.bounds }.reduce { all, next -> all.union(next) } }

    /** Draws the picture as large as the canvas allows, standing on its lower edge. */
    fun drawOn(scope: DrawScope) =
        with(scope) {
            val unit = min(a = size.width / bounds.width, b = size.height / bounds.height)
            val left = center.x - bounds.center.x * unit
            val ground = size.height - bounds.bottom * unit
            items.forEach { item ->
                paint(
                    painting = item.painting,
                    ground = Offset(x = left + item.x * unit, y = ground + item.y * unit),
                    size = item.size * unit,
                )
            }
        }
}

internal class TopicItem(val painting: CampaignPainting, val size: Float, val x: Float = 0f, val y: Float = 0f) {
    val bounds: Rect
        get() {
            val scale = size / PAINTING_UNITS
            val painted = painting.bounds
            return Rect(
                left = x + painted.left * scale,
                top = y + painted.top * scale,
                right = x + painted.right * scale,
                bottom = y + painted.bottom * scale,
            )
        }
}

/** The topic pictures by the ID of their stop. */
internal val TopicPictures: Map<String, TopicPicture> by lazy {
    mapOf(
        "farm" to TopicPicture(listOf(TopicItem(Farmhouse, size = 100f), TopicItem(AppleTree, x = 62f, size = 60f))),
        "village" to
            TopicPicture(
                listOf(
                    TopicItem(villageHouse(wall = Color(0xFFF0C9B4), roof = Holzbraun), x = -30f, size = 55f),
                    TopicItem(villageHouse(wall = Color(0xFFF6E3A0), roof = RoofRed), x = 28f, size = 60f),
                ),
            ),
        "clothes" to TopicPicture(listOf(TopicItem(FestiveOutfit, size = 100f))),
        "forest" to
            TopicPicture(
                listOf(
                    TopicItem(Fir, x = -32f, size = 72f),
                    TopicItem(Fir, x = 34f, size = 66f),
                    TopicItem(Fir, y = 6f, size = 85f),
                ),
            ),
        "lake" to TopicPicture(listOf(TopicItem(Sailboat, size = 100f))),
        "castle" to TopicPicture(listOf(TopicItem(Castle, size = 100f))),
    )
}
