/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** One, two or three stars, as many as a place on the picture journey has earned. */
internal val OneStarIcon by lazy { starIcon(radius = 11f, listOf(Offset(x = 12f, y = 13f))) }

internal val TwoStarsIcon by lazy {
    starIcon(radius = 7f, listOf(Offset(x = 6f, y = 14.5f), Offset(x = 18f, y = 9.5f)))
}

internal val ThreeStarsIcon by lazy {
    starIcon(radius = 6.4f, listOf(Offset(x = 12f, y = 6.8f), Offset(x = 6f, y = 17.4f), Offset(x = 18f, y = 17.4f)))
}

/** The corners of a star around [center], from its top clockwise. */
internal fun starCorners(center: Offset, radius: Float): List<Offset> =
    List(STAR_POINTS * 2) { index ->
        val reach = if (index % 2 == 0) radius else radius * STAR_WAIST
        val angle = (index * PI / STAR_POINTS - PI / 2).toFloat()
        Offset(x = center.x + reach * cos(angle), y = center.y + reach * sin(angle))
    }

private fun starIcon(radius: Float, centers: List<Offset>): ImageVector =
    ImageVector.Builder(
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = ICON_UNITS,
            viewportHeight = ICON_UNITS,
        )
        .path(fill = SolidColor(Color.Black)) {
            centers.forEach { center ->
                val corners = starCorners(center, radius)
                moveTo(x = corners.first().x, y = corners.first().y)
                corners.drop(1).forEach { lineTo(x = it.x, y = it.y) }
                close()
            }
        }
        .build()

private const val ICON_UNITS = 24f
private const val STAR_POINTS = 5
private const val STAR_WAIST = .48f
