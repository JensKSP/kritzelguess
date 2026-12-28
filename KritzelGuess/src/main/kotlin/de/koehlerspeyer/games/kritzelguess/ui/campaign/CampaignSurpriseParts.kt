/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui.campaign

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.withTransform

// What several surprises are made of.

/** Draws in the units of [item], with the origin where it stands. */
internal inline fun DrawScope.inUnitsOf(item: SceneItem, layout: SceneLayout, draw: DrawScope.() -> Unit) {
    val ground = layout.point(x = item.x, y = item.ground)
    val unit = item.size * layout.unit / PAINTING_UNITS
    withTransform({
        translate(left = ground.x, top = ground.y)
        scale(scaleX = if (item.isMirrored) -unit else unit, scaleY = unit, pivot = Offset.Zero)
    }) {
        draw()
    }
}

/** The dark over a picture. The drawings stay visible in it. */
internal fun DrawScope.drawDusk(share: Float) = drawRect(NightBlue.copy(alpha = share))

private val NightBlue = Color(0xFF0E1640)
