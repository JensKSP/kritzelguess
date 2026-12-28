/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui.campaign

import androidx.compose.ui.geometry.Size
import de.koehlerspeyer.games.kritzelguess.drawing.InkAnchor

// What the arrangements of all scenes are made of.

/** The room [shift] units to the right of this one's middle and [lift] units above its ground. */
internal fun SceneSpot.beside(shift: Float, lift: Float, size: Size, anchor: InkAnchor = InkAnchor.Ground) =
    copy(width = size.width, height = size.height, lift = this.lift + lift, shift = shift, anchor = anchor)

/** A point [shift] units to the right of this room's middle and [drop] units below its ground. */
internal fun SceneSpot.below(shift: Float, drop: Float) = beside(shift = shift, lift = -drop, size = Size.Zero)

/** The room for a drawing that lives in or on this building, on a [floor] in painting units. */
internal fun SceneItem.home(width: Float, height: Float, floor: Float = 0f) =
    SceneSpot(x = x, ground = ground, width = width, height = height, lift = floor * size / PAINTING_UNITS)

/** The room for a hidden drawing. Its middle is at a point of this painting. */
internal fun SceneItem.hideout(x: Float, y: Float, size: Size) =
    SceneSpot(
        x = this.x,
        ground = ground,
        width = size.width,
        height = size.height,
        lift = -y * this.size / PAINTING_UNITS - size.height / 2,
        shift = x * this.size / PAINTING_UNITS,
        anchor = InkAnchor.Center,
    )

/** Small plants at points of the same 1000 by 1000 picture that describes the land. */
internal fun scatter(plant: CampaignPainting, points: String, size: Float) =
    points.split(" ").map { point ->
        val (x, ground) = point.split(",").map { it.toFloat() / LAND_UNITS }
        SceneItem(painting = plant, x = x, ground = ground, size = size)
    }

/** The mountains behind every scene for a phone held upright. */
internal val TallPeaks =
    listOf(
        ScenePeak(x = .06f, top = .215f, width = .3f),
        ScenePeak(x = .34f, top = .16f, width = .34f),
        ScenePeak(x = .98f, top = .17f, width = .36f),
        ScenePeak(x = .66f, top = .195f, width = .3f),
    )

/** The mountains behind every scene for a wide screen. */
internal val WidePeaks =
    listOf(
        ScenePeak(x = .02f, top = .2f, width = .16f),
        ScenePeak(x = .19f, top = .16f, width = .17f),
        ScenePeak(x = .35f, top = .1f, width = .18f),
        ScenePeak(x = .52f, top = .19f, width = .15f),
        ScenePeak(x = .69f, top = .13f, width = .17f),
        ScenePeak(x = .85f, top = .18f, width = .16f),
        ScenePeak(x = 1.01f, top = .14f, width = .16f),
    )
