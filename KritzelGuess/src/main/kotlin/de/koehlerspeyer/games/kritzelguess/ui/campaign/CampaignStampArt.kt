/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui.campaign

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import de.koehlerspeyer.games.kritzelguess.ui.DOODLE_UNITS
import de.koehlerspeyer.games.kritzelguess.ui.DoodleLayer
import de.koehlerspeyer.games.kritzelguess.ui.DoodlePen
import de.koehlerspeyer.games.kritzelguess.ui.drawLayer
import de.koehlerspeyer.games.kritzelguess.ui.limb
import de.koehlerspeyer.games.kritzelguess.ui.theme.Butter
import de.koehlerspeyer.games.kritzelguess.ui.theme.Geranienrot
import de.koehlerspeyer.games.kritzelguess.ui.theme.Lebkuchen
import de.koehlerspeyer.games.kritzelguess.ui.theme.Lodengruen
import de.koehlerspeyer.games.kritzelguess.ui.theme.Paper
import de.koehlerspeyer.games.kritzelguess.ui.theme.RautenWeiss
import de.koehlerspeyer.games.kritzelguess.ui.theme.Senf
import kotlin.math.PI

/**
 * The farm's stamp: a cowbell, then a flower on it, then two twigs around it. Each stage adds a shape, so the progress
 * shows without any colour.
 */
internal fun DrawScope.drawCowbellStamp(details: Int) = inStampUnits {
    val isFinished = details >= ALL_DETAILS
    drawCircle(color = Paper, radius = EDGE, center = Middle)
    drawEdge(Lebkuchen)
    if (isFinished) drawCircle(color = Butter, radius = RIM, center = Middle)
    drawCircle(color = Lebkuchen, radius = RIM, center = Middle, style = Stroke(RIM_LINE))
    if (isFinished) {
        Twig.forEach { drawLayer(it) }
        scale(scaleX = -1f, scaleY = 1f, pivot = Middle) { Twig.forEach { drawLayer(it) } }
    }
    Bell.forEach { drawLayer(it) }
    if (details > 1) Flower.forEach { drawLayer(it) }
}

/**
 * The outline of a stamp that is still missing, in the [color] of the page's other lines. A stop without a motif of its
 * own shows an empty ring.
 */
internal fun DrawScope.drawEmptyStamp(color: Color, hasBell: Boolean) = inStampUnits {
    drawEdge(color)
    drawCircle(color = color, radius = RIM, center = Middle, style = Stroke(EMPTY_LINE))
    if (hasBell) {
        val style = Stroke(width = EMPTY_LINE, cap = StrokeCap.Round, join = StrokeJoin.Round)
        BellOutline.forEach { drawPath(it.path, color, style = style) }
    }
}

private fun DrawScope.inStampUnits(draw: DrawScope.() -> Unit) {
    val unit = size.minDimension / DOODLE_UNITS
    translate(left = center.x - Middle.x * unit, top = center.y - Middle.y * unit) {
        scale(scale = unit, pivot = Offset.Zero) { draw() }
    }
}

// The perforated edge of a postage stamp, with a whole number of dashes around the circle.
private fun DrawScope.drawEdge(color: Color) {
    val period = (2 * PI * EDGE / EDGE_DASHES).toFloat()
    drawCircle(
        color = color,
        radius = EDGE,
        center = Middle,
        style =
            Stroke(
                width = EDGE_LINE,
                cap = StrokeCap.Round,
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(DASH, period - DASH)),
            ),
    )
}

private const val BELL = "M17.9,15.4 H30.1 L33.4,31 Q24,34.4 14.6,31 Z"
private const val HANDLE = "M19.6,15.2 Q19.6,10.2 24,10.2 Q28.4,10.2 28.4,15.2"
private const val CLAPPER = "M21.9,34.9 a2.1,2.1 0 1,0 4.2,0 a2.1,2.1 0 1,0 -4.2,0 Z"
private val BellPen = DoodlePen(1.1f)

private val Bell: List<DoodleLayer> by lazy {
    limb(HANDLE, width = 1.6f, color = Lebkuchen) +
        DoodleLayer(CLAPPER, fill = Lebkuchen, pen = BellPen) +
        DoodleLayer(BELL, fill = Senf, pen = BellPen)
}

private val BellOutline by lazy {
    // The open lower half of the clapper, so no line runs behind the bell.
    listOf(BELL, HANDLE, "M22,34.2 a2.1,2.1 0 1,0 4,0").map { DoodleLayer(it) }
}

// Five petals turned around the middle of the bell.
private val Flower by lazy {
    listOf(
        DoodleLayer(
            path = "M22,20.8 a2,2 0 1,0 4,0 a2,2 0 1,0 -4,0 Z",
            fill = RautenWeiss,
            pen = DoodlePen(.7f),
            copies = 5,
        ),
        DoodleLayer("M22.3,24 a1.7,1.7 0 1,0 3.4,0 a1.7,1.7 0 1,0 -3.4,0 Z", fill = Geranienrot, pen = DoodlePen(.7f)),
    )
}

// The left twig climbs along the rim. Each pair of leaves is drawn at the lowest point and turned to its place.
private val Twig by lazy {
    val pen = DoodlePen(.9f, Lodengruen)
    listOf(DoodleLayer("M20.2,39.3 A15.8,15.8 0 0,1 8.4,21.3", pen = pen)) +
        listOf(26f, 44f, 62f, 80f).map { turn ->
            DoodleLayer(
                path =
                    "M24,39.8 Q21.8,42.8 19.8,42 Q20.6,39.4 24,39.8 Z " +
                        "M24,39.8 Q21.4,39.6 20.4,36.8 Q23.4,36.6 24,39.8 Z",
                fill = Lodengruen,
                pen = null,
                turn = turn,
            )
        }
}

private val Middle = Offset(x = DOODLE_UNITS / 2, y = DOODLE_UNITS / 2)
private const val ALL_DETAILS = 3
private const val EDGE = 22.6f
private const val EDGE_LINE = 1.6f
private const val EDGE_DASHES = 40
private const val DASH = .7f
private const val RIM = 19.7f
private const val RIM_LINE = 1.2f
private const val EMPTY_LINE = .9f
