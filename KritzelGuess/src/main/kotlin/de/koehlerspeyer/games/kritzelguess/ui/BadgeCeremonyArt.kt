/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import de.koehlerspeyer.games.kritzelguess.game.Badge
import de.koehlerspeyer.games.kritzelguess.ui.theme.Aprikose
import de.koehlerspeyer.games.kritzelguess.ui.theme.Geranienrot
import de.koehlerspeyer.games.kritzelguess.ui.theme.Himmelblau
import de.koehlerspeyer.games.kritzelguess.ui.theme.Lebkuchen
import de.koehlerspeyer.games.kritzelguess.ui.theme.Senf
import de.koehlerspeyer.games.kritzelguess.ui.theme.Wiese
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random

/**
 * The pencil sketch of [badge]'s pin while [progress] runs from 0 to 1: two quick passes round the rim, the face, then
 * the motif. With reduced motion the whole sketch fades in instead, without the pencil.
 */
@Composable
internal fun PinSketch(badge: Badge, size: Dp, outline: Color, isMotionReduced: Boolean, progress: () -> Float) {
    Box(Modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(Modifier.size(size).graphicsLayer { alpha = if (isMotionReduced) progress() else 1f }) {
            drawSketch(if (isMotionReduced) 1f else progress(), outline)
        }
        Icon(
            imageVector = badge.icon,
            contentDescription = null,
            modifier =
                Modifier.size(size * MOTIF_SHARE).graphicsLayer {
                    alpha = if (isMotionReduced) progress() else progress().progressIn(MOTIF_START..1f) * MOTIF_ALPHA
                },
            tint = outline,
        )
        if (!isMotionReduced) {
            SketchPencil(size, outline, progress)
        }
    }
}

// The pencil that draws the sketch; it leaves when the sketch is done.
@Composable
private fun BoxScope.SketchPencil(size: Dp, outline: Color, progress: () -> Float) {
    val pencil = size * PENCIL_SHARE
    Icon(
        imageVector = Icons.Rounded.Edit,
        contentDescription = null,
        tint = outline,
        modifier =
            // The sketch is drawn from the left edge in either layout direction, and so is the pencil's path.
            Modifier.align(AbsoluteAlignment.TopLeft)
                .size(pencil)
                .absoluteOffset {
                    val tip = pencilTip(progress = progress(), radius = (size / 2).toPx())
                    // The pencil's tip is at its lower left corner.
                    IntOffset(x = tip.x.roundToInt(), y = (tip.y - pencil.toPx()).roundToInt())
                }
                .graphicsLayer { alpha = if (progress() < 1f) 1f else 0f },
    )
}

private fun DrawScope.drawSketch(progress: Float, ink: Color) {
    val radius = size.minDimension / 2
    val line = SKETCH_LINE.dp.toPx()
    val stroke = Stroke(width = line, cap = StrokeCap.Round)
    val rim = radius - line
    sketchArc(radius = rim, share = progress.progressIn(0f..RIM_END), color = ink, stroke = stroke)
    sketchArc(
        radius = rim * SECOND_PASS,
        share = progress.progressIn(SECOND_START..SECOND_END),
        color = ink.copy(alpha = .5f),
        stroke = stroke,
    )
    sketchArc(
        radius = radius * FACE_SHARE,
        share = progress.progressIn(FACE_START..MOTIF_START),
        color = ink,
        stroke = stroke,
    )
}

private fun DrawScope.sketchArc(radius: Float, share: Float, color: Color, stroke: Stroke) {
    if (share <= 0f) return
    drawArc(
        color = color,
        startAngle = START_ANGLE,
        sweepAngle = FULL_TURN * share,
        useCenter = false,
        topLeft = Offset(x = center.x - radius, y = center.y - radius),
        size = Size(radius * 2, radius * 2),
        style = stroke,
    )
}

// The pencil follows the rim during the first pass and the face after it.
private fun pencilTip(progress: Float, radius: Float): Offset {
    val (share, distance) =
        when {
            progress < RIM_END -> progress.progressIn(0f..RIM_END) to radius
            progress < FACE_START -> 1f to radius
            else -> progress.progressIn(FACE_START..MOTIF_START) to radius * FACE_SHARE
        }
    val angle = (START_ANGLE + FULL_TURN * share) * PI.toFloat() / HALF_TURN
    return Offset(x = radius + distance * cos(angle), y = radius + distance * sin(angle))
}

/** A crayon shaving that the first band hit throws off the pin. */
private data class Shaving(val angle: Float, val speed: Float, val spin: Float, val color: Color, val length: Float)

/** The shavings of one pin; the same badge always throws the same ones. */
internal class ConfettiBurst(seed: Int) {
    private val shavings =
        Random(seed).let { random ->
            List(SHAVINGS) {
                Shaving(
                    angle = (random.nextFloat() - .5f) * CONE + UPWARD,
                    speed = SPEED_MIN + random.nextFloat() * SPEED_RANGE,
                    spin = (random.nextFloat() - .5f) * SPIN,
                    color = CrayonColors[random.nextInt(CrayonColors.size)],
                    length = LENGTH_MIN + random.nextFloat() * LENGTH_RANGE,
                )
            }
        }

    /** Draws the burst [ageMs] after it left [origin]; it falls, turns and fades within [CONFETTI_MS]. */
    fun DrawScope.draw(origin: Offset, ageMs: Long) {
        if (ageMs !in 0 until CONFETTI_MS) return
        val seconds = ageMs / MILLIS
        val fade = 1f - ageMs.toFloat().progressIn(CONFETTI_MS * FADE_FROM..CONFETTI_MS.toFloat())
        val unit = 1.dp.toPx()
        shavings.forEach { shaving ->
            val x = origin.x + cos(shaving.angle) * shaving.speed * unit * seconds
            val y = origin.y + sin(shaving.angle) * shaving.speed * unit * seconds + GRAVITY * unit * seconds * seconds
            rotate(degrees = shaving.spin * seconds, pivot = Offset(x = x, y = y)) {
                drawLine(
                    color = shaving.color.copy(alpha = fade),
                    start = Offset(x = x - shaving.length * unit / 2, y = y),
                    end = Offset(x = x + shaving.length * unit / 2, y = y),
                    strokeWidth = SHAVING_WIDTH * unit,
                    cap = StrokeCap.Round,
                )
            }
        }
    }
}

/** How long the shavings fly. */
internal const val CONFETTI_MS = 1_400L

private val CrayonColors = listOf(Senf, Geranienrot, Himmelblau, Wiese, Aprikose, Lebkuchen)

private const val MOTIF_SHARE = .5f
private const val MOTIF_START = .78f
private const val MOTIF_ALPHA = .6f
private const val PENCIL_SHARE = .26f
private const val SKETCH_LINE = 2f
private const val FACE_SHARE = .72f
private const val RIM_END = .4f
private const val SECOND_START = .25f
private const val SECOND_END = .6f
private const val SECOND_PASS = .97f
private const val FACE_START = .5f
private const val START_ANGLE = -90f
private const val HALF_TURN = 180f
private const val SHAVINGS = 28
private const val CONE = 2.6f
private const val UPWARD = -PI.toFloat() / 2
private const val SPEED_MIN = 120f
private const val SPEED_RANGE = 220f
private const val SPIN = 900f
private const val LENGTH_MIN = 6f
private const val LENGTH_RANGE = 8f
private const val SHAVING_WIDTH = 3.5f
private const val GRAVITY = 520f
private const val FADE_FROM = .6f
private const val MILLIS = 1_000f
