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
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import de.koehlerspeyer.games.kritzelguess.ui.DoodleLayer
import de.koehlerspeyer.games.kritzelguess.ui.DoodlePen
import de.koehlerspeyer.games.kritzelguess.ui.drawLayer
import de.koehlerspeyer.games.kritzelguess.ui.theme.Geranienrot
import de.koehlerspeyer.games.kritzelguess.ui.theme.Holzbraun
import de.koehlerspeyer.games.kritzelguess.ui.theme.Paper
import de.koehlerspeyer.games.kritzelguess.ui.theme.RautenWeiss

/**
 * Something painted in a scene or on the map, such as a tree or a house. It is about 100 units wide and stands on the
 * origin. Paintings use flat colours without ink outlines, so that the player's drawings are the only dark lines.
 */
internal class CampaignPainting(val layers: List<DoodleLayer>) {
    /** The painted area in units, with the width of its lines. */
    val bounds: Rect by lazy {
        layers
            .map { layer -> layer.path.getBounds().inflate((layer.pen?.width ?: 0f) / 2) }
            .reduce { all, next -> all.union(next) }
    }
}

internal fun Rect.union(other: Rect) =
    Rect(
        left = minOf(a = left, b = other.left),
        top = minOf(a = top, b = other.top),
        right = maxOf(a = right, b = other.right),
        bottom = maxOf(a = bottom, b = other.bottom),
    )

/** Draws [painting] with 100 of its units as [size] pixels, standing on [ground]. */
internal fun DrawScope.paint(painting: CampaignPainting, ground: Offset, size: Float, isMirrored: Boolean = false) {
    val unit = size / PAINTING_UNITS
    translate(left = ground.x, top = ground.y) {
        scale(scaleX = if (isMirrored) -unit else unit, scaleY = unit, pivot = Offset.Zero) {
            painting.layers.forEach { drawLayer(it) }
        }
    }
}

internal const val PAINTING_UNITS = 100f

/** A filled area without an outline. */
internal fun area(path: String, color: Color) = DoodleLayer(path, fill = color, pen = null)

internal fun line(path: String, width: Float, color: Color) = DoodleLayer(path, pen = DoodlePen(width, color))

internal fun oval(x: Float, y: Float, radiusX: Float, radiusY: Float, color: Color): DoodleLayer {
    val across = 2 * radiusX
    val arc = "a$radiusX,$radiusY 0 1,0"
    return area("M${x - radiusX},$y $arc $across,0 $arc ${-across},0 Z", color)
}

internal fun disc(x: Float, y: Float, radius: Float, color: Color) =
    oval(x = x, y = y, radiusX = radius, radiusY = radius, color = color)

internal fun box(x: Float, y: Float, width: Float, height: Float, color: Color) =
    area("M$x,$y h$width v$height h${-width} Z", color)

internal val AppleTree by lazy {
    CampaignPainting(
        listOf(
            area("M-6,0 L-4,-40 H4 L6,0 Z", Holzbraun),
            area(discs(radius = 22f, listOf(Offset(x = -22f, y = -54f), Offset(x = 22f, y = -54f))), Leaves),
            disc(x = 0f, y = -72f, radius = 30f, color = Leaves),
            disc(x = -10f, y = -84f, radius = 18f, color = Color(0xFF8DB462)),
            area(
                discs(
                    radius = 4.6f,
                    listOf(
                        Offset(x = -18f, y = -62f),
                        Offset(x = 6f, y = -78f),
                        Offset(x = 20f, y = -54f),
                        Offset(x = -2f, y = -52f),
                        Offset(x = 14f, y = -90f),
                    ),
                ),
                Geranienrot,
            ),
        ),
    )
}

internal val Fir by lazy {
    CampaignPainting(
        listOf(
            box(x = -5f, y = -12f, width = 10f, height = 12f, color = Holzbraun),
            area(
                "M0,-112 L24,-74 H13 L32,-42 H18 L40,-10 H-40 L-18,-42 H-32 L-13,-74 H-24 Z",
                Color(0xFF4F7350),
            ),
            area("M0,-112 L24,-74 H13 L32,-42 H18 L40,-10 H6 Z", Color(0xFF44664A)),
        ),
    )
}

internal val Sheep by lazy {
    CampaignPainting(
        listOf(
            line("M-18,-16 V0 M-8,-14 V0 M10,-14 V0 M20,-16 V0", width = 5f, color = Wool),
            oval(x = 0f, y = -30f, radiusX = 32f, radiusY = 18f, color = Paper),
            area(
                discs(
                    radius = 11f,
                    listOf(
                        Offset(x = -22f, y = -38f),
                        Offset(x = -6f, y = -45f),
                        Offset(x = 12f, y = -44f),
                        Offset(x = 26f, y = -34f),
                        Offset(x = -28f, y = -26f),
                    ),
                ),
                Paper,
            ),
            oval(x = -36f, y = -40f, radiusX = 9f, radiusY = 12f, color = Wool),
            oval(x = -27f, y = -46f, radiusX = 6f, radiusY = 3f, color = Wool),
            disc(x = -38f, y = -42f, radius = 1.8f, color = Paper),
        ),
    )
}

internal val HayBale by lazy {
    CampaignPainting(
        listOf(
            disc(x = 0f, y = -26f, radius = 26f, color = Color(0xFFE3BC55)),
            line(
                "M-4,-26 a4,4 0 1 1 6,4 a10,10 0 1 1 8,-12 a17,17 0 1 1 -26,6",
                width = 3f,
                color = Color(0xFFC69A36),
            ),
        ),
    )
}

internal val Fence by lazy {
    CampaignPainting(
        listOf(
            line("M-62,-26 H62 M-62,-12 H62", width = 4f, color = Wood),
            line("M-45,0 V-34 M-15,0 V-34 M15,0 V-34 M45,0 V-34", width = 5.5f, color = WoodJoint),
        ),
    )
}

/** Trodden earth with scattered grain. */
internal val FeedPatch by lazy {
    CampaignPainting(
        listOf(
            oval(x = 0f, y = -6f, radiusX = 50f, radiusY = 8f, color = Color(0xFFD9C08A)),
            line(
                "M-34,-6 l3,1 M-24,-9 l3,1 M-14,-3 l3,1 M-4,-8 l3,1 M6,-4 l3,1 M16,-9 l3,1 M25,-4 l3,1 M35,-7 l3,1",
                width = 2.2f,
                color = Wood,
            ),
        ),
    )
}

internal val Puddle by lazy {
    CampaignPainting(
        listOf(
            oval(x = 0f, y = -5f, radiusX = 60f, radiusY = 9f, color = Color(0xFF8CB9D6)),
            oval(x = -12f, y = -7f, radiusX = 26f, radiusY = 3.4f, color = Color(0xFFA5CAE2)),
        ),
    )
}

internal val Sun by lazy {
    CampaignPainting(listOf(disc(x = 0f, y = 0f, radius = PAINTING_UNITS / 2, color = Color(0xFFF6D57A))))
}

internal val Cloud by lazy {
    CampaignPainting(
        listOf(
            oval(x = 0f, y = 0f, radiusX = 44f, radiusY = 17f, color = RautenWeiss),
            oval(x = -20f, y = -10f, radiusX = 20f, radiusY = 16f, color = RautenWeiss),
            oval(x = 14f, y = -14f, radiusX = 24f, radiusY = 20f, color = RautenWeiss),
        ),
    )
}

internal val GrassTuft by lazy {
    CampaignPainting(listOf(line("M0,0 L-5,-7.5 M0,0 V-9.5 M0,0 L5,-7.5", width = 1.8f, color = Color(0xFF7E9E57))))
}

internal val Flowers by lazy {
    CampaignPainting(
        listOf(
            disc(x = -5f, y = -3f, radius = 2.8f, color = Geranienrot),
            disc(x = 5f, y = 0f, radius = 2.8f, color = RautenWeiss),
        ),
    )
}

private fun discs(radius: Float, centers: List<Offset>): String {
    val across = 2 * radius
    return centers.joinToString(" ") {
        "M${it.x - radius},${it.y} a$radius,$radius 0 1,0 $across,0 a$radius,$radius 0 1,0 ${-across},0 Z"
    }
}

/** Light wood of beams, boards and fences. */
internal val Wood = Color(0xFFA9713F)
internal val WoodJoint = Color(0xFF946035)
private val Leaves = Color(0xFF7FA653)
private val Wool = Color(0xFF4A4038)
