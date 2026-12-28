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
import de.koehlerspeyer.games.kritzelguess.ui.DoodleHaze
import de.koehlerspeyer.games.kritzelguess.ui.DoodleLayer
import de.koehlerspeyer.games.kritzelguess.ui.DoodlePen
import de.koehlerspeyer.games.kritzelguess.ui.drawLayer
import de.koehlerspeyer.games.kritzelguess.ui.theme.Holzbraun
import de.koehlerspeyer.games.kritzelguess.ui.theme.RautenWeiss

/**
 * Something painted in a scene or on the map, such as a tree or a house. It is about 100 units wide and stands on the
 * origin. Paintings use flat colours without ink outlines, so that the player's drawings are the only dark lines. The
 * [lively] parts are in front of the [layers].
 */
internal class CampaignPainting(val layers: List<DoodleLayer>, val lively: List<LivelyPart> = emptyList()) {
    /** The painted area in units while nothing moves. */
    val bounds: Rect by lazy { (layers + lively.flatMap { it.still }).bounds() }

    /** The same painting with more that moves. */
    fun having(vararg parts: LivelyPart) = CampaignPainting(layers = layers, lively = lively + parts)
}

/** The area of all these layers, with the width of their lines. */
internal fun List<DoodleLayer>.bounds() = map { layer ->
    layer.path.getBounds().inflate((layer.pen?.width ?: 0f) / 2)
}
    .reduce(Rect::union)

internal fun Rect.union(other: Rect) =
    Rect(
        left = minOf(a = left, b = other.left),
        top = minOf(a = top, b = other.top),
        right = maxOf(a = right, b = other.right),
        bottom = maxOf(a = bottom, b = other.bottom),
    )

/** Draws [painting] at rest with 100 of its units as [size] pixels, standing on [ground]. */
internal fun DrawScope.paint(
    painting: CampaignPainting,
    ground: Offset,
    size: Float,
    isMirrored: Boolean = false,
    haze: DoodleHaze = DoodleHaze(),
) {
    val placed = PlacedPainting(painting = painting, ground = ground, size = size, isMirrored = isMirrored)
    inPainting(placed) {
        painting.layers.forEach { drawLayer(it, haze) }
        painting.lively.forEach { part -> part.still.forEach { drawLayer(it, haze) } }
    }
}

/** Draws in the units of a painting. */
internal fun DrawScope.inPainting(placed: PlacedPainting, draw: DrawScope.() -> Unit) {
    val unit = placed.size / PAINTING_UNITS
    translate(left = placed.ground.x, top = placed.ground.y) {
        scale(scaleX = if (placed.isMirrored) -unit else unit, scaleY = unit, pivot = Offset.Zero, block = draw)
    }
}

internal const val PAINTING_UNITS = 100f

/** How far trees lean in the wind. */
internal const val TREE_LEAN = .075f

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

internal val LeafyTree by lazy {
    CampaignPainting(
        layers = emptyList(),
        lively =
            listOf(
                bending(
                    listOf(
                        area("M-6,0 L-4,-40 H4 L6,0 Z", Holzbraun),
                        area(
                            discs(radius = 22f, listOf(Offset(x = -22f, y = -54f), Offset(x = 22f, y = -54f))),
                            Leaves,
                        ),
                        disc(x = 0f, y = -72f, radius = 30f, color = Leaves),
                        disc(x = -10f, y = -84f, radius = 18f, color = Color(0xFF8DB462)),
                    ),
                    lean = TREE_LEAN,
                ),
            ),
    )
}

internal val Fir by lazy {
    CampaignPainting(
        layers = emptyList(),
        lively =
            listOf(
                bending(
                    listOf(
                        box(x = -5f, y = -12f, width = 10f, height = 12f, color = Holzbraun),
                        area(
                            "M0,-112 L24,-74 H13 L32,-42 H18 L40,-10 H-40 L-18,-42 H-32 L-13,-74 H-24 Z",
                            Color(0xFF4F7350),
                        ),
                        area("M0,-112 L24,-74 H13 L32,-42 H18 L40,-10 H6 Z", Color(0xFF44664A)),
                    ),
                    lean = TREE_LEAN,
                ),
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

internal val Cloud by lazy {
    CampaignPainting(
        layers = emptyList(),
        lively =
            listOf(
                drifting(
                    listOf(
                        oval(x = 0f, y = 0f, radiusX = 44f, radiusY = 17f, color = RautenWeiss),
                        oval(x = -20f, y = -10f, radiusX = 20f, radiusY = 16f, color = RautenWeiss),
                        oval(x = 14f, y = -14f, radiusX = 24f, radiusY = 20f, color = RautenWeiss),
                    ),
                    way = Offset(x = 24f, y = 0f),
                    every = 38f,
                ),
            ),
    )
}

internal val GrassTuft by lazy {
    CampaignPainting(listOf(line("M0,0 L-5,-7.5 M0,0 V-9.5 M0,0 L5,-7.5", width = 1.8f, color = Color(0xFF7E9E57))))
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
