/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui

import android.animation.ValueAnimator
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.IntSize
import de.koehlerspeyer.games.kritzelguess.drawing.DrawingBounds
import de.koehlerspeyer.games.kritzelguess.ui.theme.Butter

/**
 * Golden light on every sheet of paper around its [freeArea] and confetti over it, while the robot celebrates. It takes
 * no touches, and without animations only the light shows.
 */
@Composable
internal fun SuccessShine(isSuccess: Boolean, modifier: Modifier, freeArea: (IntSize) -> DrawingBounds) {
    val glow by animateFloatAsState(if (isSuccess) 1f else 0f, label = "success glow")
    val ageMs = remember { Animatable(CONFETTI_END_MS) }
    LaunchedEffect(isSuccess) {
        if (isSuccess && ValueAnimator.areAnimatorsEnabled()) {
            ageMs.snapTo(0f)
            ageMs.animateTo(CONFETTI_END_MS, tween(CONFETTI_END_MS.toInt(), easing = LinearEasing))
        } else {
            // A quick player has cut the flight short.
            ageMs.snapTo(CONFETTI_END_MS)
        }
    }
    val bursts = remember { ConfettiOrigins.indices.map { ConfettiBurst(seed = it) } }
    Canvas(modifier) {
        val free = freeArea(IntSize(width = size.width.toInt(), height = size.height.toInt()))
        val room = Rect(left = free.left, top = free.top, right = free.right, bottom = free.bottom)
        if (glow > 0) {
            val gold = lerp(start = Color.White, stop = Butter, fraction = glow)
            val light =
                Brush.radialGradient(
                    GLOW_START to Color.White,
                    1f to gold,
                    center = room.center,
                    radius = room.maxDimension * GLOW_SHARE,
                )
            // Like a marker, it colors the paper and leaves the lines dark.
            drawRect(light, blendMode = BlendMode.Multiply)
        }
        bursts.forEachIndexed { index, burst ->
            val (x, y) = ConfettiOrigins[index]
            val origin = Offset(x = room.left + x * room.width, y = room.top + y * room.height)
            with(burst) { draw(origin = origin, ageMs = (ageMs.value - index * BURST_GAP_MS).toLong()) }
        }
    }
}

private const val GLOW_START = .4f
private const val GLOW_SHARE = .7f

// As shares of the paper, beside the middle where most drawings are.
private val ConfettiOrigins = listOf(.15f to .5f, .85f to .45f, .5f to .3f, .1f to .3f, .9f to .25f)
private const val BURST_GAP_MS = 220f
private val CONFETTI_END_MS = CONFETTI_MS + BURST_GAP_MS * (ConfettiOrigins.size - 1)
