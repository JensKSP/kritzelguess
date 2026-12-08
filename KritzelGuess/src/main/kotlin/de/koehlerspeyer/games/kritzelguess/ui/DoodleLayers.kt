/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.vector.PathParser
import de.koehlerspeyer.games.kritzelguess.ui.theme.Ink

/**
 * One shape of a small doodle drawn in a 48-unit-wide box: an optional fill, then an optional outline. [copies] repeats
 * the shape around the centre of the box, turned by [turn] degrees first.
 */
internal class DoodleLayer(
    path: String,
    val fill: Color? = null,
    val pen: DoodlePen? = DoodlePen(DOODLE_OUTLINE),
    val copies: Int = 1,
    val turn: Float = 0f,
) {
    val path: Path = PathParser().parsePathString(path).toPath()
}

/** The outline of a layer; the gingerbread icing is piped in dots. */
internal data class DoodlePen(val width: Float, val color: Color = Ink, val isDotted: Boolean = false)

/** A limb, braid or rope: a coloured stroke with an ink edge on both sides. */
internal fun limb(path: String, width: Float, color: Color): List<DoodleLayer> =
    listOf(
        DoodleLayer(path, pen = DoodlePen(width + LIMB_EDGE)),
        DoodleLayer(path, pen = DoodlePen(width, color)),
    )

/** Draws [layer] in doodle units; the caller scales the canvas to fit. */
internal fun DrawScope.drawLayer(layer: DoodleLayer) {
    repeat(layer.copies) { copy ->
        rotate(degrees = layer.turn + copy * FULL_TURN / layer.copies, pivot = Offset(x = CENTER, y = CENTER)) {
            layer.fill?.let { drawPath(layer.path, it) }
            layer.pen?.let { pen ->
                drawPath(
                    path = layer.path,
                    color = pen.color,
                    style =
                        Stroke(
                            width = pen.width,
                            cap = StrokeCap.Round,
                            join = StrokeJoin.Round,
                            pathEffect = if (pen.isDotted) PathEffect.dashPathEffect(ICING_DOTS) else null,
                        ),
                )
            }
        }
    }
}

/** Width of the doodle box in units. */
internal const val DOODLE_UNITS = 48f
internal const val FULL_TURN = 360f
private const val CENTER = DOODLE_UNITS / 2
private const val DOODLE_OUTLINE = 1.6f
private const val LIMB_EDGE = 1.6f
private val ICING_DOTS = floatArrayOf(1.4f, 1.4f)

// Costume colours shared by the player symbols and the dancers.
internal val HatGreen = Color(0xFF4E6B3C)
internal val HatBand = Color(0xFF33402B)
internal val GamsGrey = Color(0xFF9A8F7E)
internal val BowRed = Color(0xFFC8323C)
internal val Coal = Color(0xFF2A2A2E)
