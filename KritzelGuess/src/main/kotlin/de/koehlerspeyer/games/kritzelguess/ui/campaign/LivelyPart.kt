/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui.campaign

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Matrix
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.withTransform
import de.koehlerspeyer.games.kritzelguess.ui.DoodleLayer
import de.koehlerspeyer.games.kritzelguess.ui.drawLayer
import de.koehlerspeyer.games.kritzelguess.ui.polygon
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

/** A part of a painting that the wind or the water moves, always slowly and only a little. */
internal data class LivelyPart(
    /** How it looks where nothing moves, such as in a small picture on a button. */
    val still: List<DoodleLayer>,
    /** All the room it ever takes, in units of the painting. */
    val room: Rect,
    val draw: DrawScope.(seconds: Float) -> Unit,
)

/**
 * Bends in the wind. Its foot at the height [ground] stays where it is, and what hangs down from there swings. Each
 * unit of height moves by up to [lean] units.
 */
internal fun bending(layers: List<DoodleLayer>, lean: Float, ground: Float = 0f, delay: Float = 0f): LivelyPart {
    val area = layers.bounds()
    val most = lean * maxOf(a = abs(ground - area.top), b = abs(area.bottom - ground))
    return LivelyPart(still = layers, room = area.widerBy(most)) { seconds ->
        val now = lean * wind(seconds - delay)
        withTransform({ transform(leaning(now, ground)) }) { layers.forEach { drawLayer(it) } }
    }
}

/** Goes there and back over the [way] in both directions, once in [every] so many seconds. */
internal fun drifting(layers: List<DoodleLayer>, way: Offset, every: Float): LivelyPart {
    val area = layers.bounds()
    val room = area.translate(way).union(area.translate(-way))
    return LivelyPart(still = layers, room = room) { seconds ->
        val now = way * swing(seconds, every)
        translate(left = now.x, top = now.y) { layers.forEach { drawLayer(it) } }
    }
}

/**
 * A long pennant that waves to the right from the top of its pole at [top]. It looks different from the flag that the
 * player can draw.
 */
internal fun pennant(top: Offset, color: Color): LivelyPart {
    val room = Rect(offset = top, size = Pennant).inflate(PENNANT_WAVE)
    return LivelyPart(still = listOf(pennantAt(top, color, seconds = 0f)), room = room) { seconds ->
        drawLayer(pennantAt(top, color, seconds))
    }
}

/** Smoke from the chimney at [top]. The wind carries it to the right. */
internal fun smoke(top: Offset): LivelyPart {
    val room =
        Rect(
            left = top.x - SMALLEST_PUFF - PUFF_SWAY,
            top = top.y - SMOKE_HEIGHT - LARGEST_PUFF,
            right = top.x + SMOKE_WAY + LARGEST_PUFF + PUFF_SWAY,
            bottom = top.y + SMALLEST_PUFF,
        )
    return LivelyPart(still = emptyList(), room = room) { seconds ->
        repeat(PUFFS) { puff -> drawPuff(top, age = (seconds / SMOKE_SECONDS + puff / PUFFS.toFloat()).mod(1f)) }
    }
}

// A puff of an [age] from 0 to 1. It grows and gets thinner on its way.
private fun DrawScope.drawPuff(top: Offset, age: Float) {
    val across = SMOKE_WAY * age * age + PUFF_SWAY * swing(age, every = 1f)
    drawCircle(
        color = Smoke,
        radius = SMALLEST_PUFF + (LARGEST_PUFF - SMALLEST_PUFF) * age,
        center = top + Offset(x = across, y = -SMOKE_HEIGHT * age),
        alpha = SMOKE_ALPHA * minOf(a = age * PUFF_COMES, b = 1f) * (1 - age * age),
    )
}

private fun pennantAt(top: Offset, color: Color, seconds: Float): DoodleLayer {
    // The middle of the cloth, [share] of the way from the pole to its tip. Next to the pole it cannot wave.
    fun middle(share: Float) =
        top + Offset(x = share * Pennant.width, y = Pennant.height / 2 + share * wave(share, seconds))
    val points = (0 until PENNANT_STEPS).map { step -> step / PENNANT_STEPS.toFloat() }
    fun edge(side: Int) = points.map { share ->
        middle(share) + Offset(x = 0f, y = side * Pennant.height / 2 * (1 - share))
    }
    return DoodleLayer(polygon(edge(side = -1) + middle(1f) + edge(side = 1).asReversed()), fill = color, pen = null)
}

private fun wave(share: Float, seconds: Float) =
    PENNANT_WAVE * swing(seconds - share * WAVE_LATER, every = WAVE_SECONDS)

// Never the same twice in a row, like real wind. From -1 to 1.
private fun wind(seconds: Float) =
    GUST * swing(seconds, every = GUST_SECONDS) + (1 - GUST) * swing(seconds, every = BREEZE_SECONDS)

private fun swing(seconds: Float, every: Float) = sin(2 * PI.toFloat() * seconds / every)

// Moves everything above the [ground] to the right and everything below it to the left.
private fun leaning(lean: Float, ground: Float) =
    Matrix().apply {
        values[Matrix.SkewX] = -lean
        values[Matrix.TranslateX] = lean * ground
    }

private fun Rect.widerBy(more: Float) = copy(left = left - more, right = right + more)

private const val GUST = .7f
private const val GUST_SECONDS = 5.2f
private const val BREEZE_SECONDS = 2.9f

private val Pennant = Size(width = 21f, height = 9f)
private const val PENNANT_STEPS = 8
private const val PENNANT_WAVE = 3f
private const val WAVE_LATER = 1.1f
private const val WAVE_SECONDS = 1.7f

private val Smoke = Color(0xFFEEF0F2)
private const val PUFFS = 8
private const val SMOKE_SECONDS = 8f
private const val SMOKE_HEIGHT = 56f
private const val SMOKE_WAY = 24f
private const val SMOKE_ALPHA = .95f
private const val SMALLEST_PUFF = 4.6f
private const val LARGEST_PUFF = 12f
private const val PUFF_SWAY = 1.6f
private const val PUFF_COMES = 8f
