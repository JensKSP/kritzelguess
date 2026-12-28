/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui.campaign

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import de.koehlerspeyer.games.kritzelguess.ui.theme.Geranienrot
import de.koehlerspeyer.games.kritzelguess.ui.theme.Himmelblau
import de.koehlerspeyer.games.kritzelguess.ui.theme.Ink
import de.koehlerspeyer.games.kritzelguess.ui.theme.RautenWeiss
import de.koehlerspeyer.games.kritzelguess.ui.theme.Senf
import kotlin.math.PI
import kotlin.math.pow
import kotlin.math.sin

// What flies around the robot while it greets somebody, in the units of its head.

/** Colourful paper bursts above the hat and rains down. */
internal fun DrawScope.drawConfetti(seconds: Float) {
    val age = seconds - CONFETTI_AT
    if (age <= 0) return
    val alpha = 1 - share(seconds, start = 1.7f, length = .6f)
    repeat(CONFETTI) { piece ->
        val side = piece * SCATTER % CONFETTI / (CONFETTI - 1f) * 2 - 1
        val speed = 30f + piece % 5 * 6
        val place = Offset(x = 24 + side * 30 * age, y = 6 - speed * age + FALL * age * age)
        rotate(degrees = piece * 40 + seconds * 260, pivot = place) {
            drawRect(
                color = ConfettiColors[piece % ConfettiColors.size].copy(alpha = alpha),
                topLeft = place - Offset(x = 2.4f, y = 1.6f),
                size = Size(width = 4.8f, height = 3.2f),
            )
        }
    }
}

/** The ring in the hand, and one bubble after the other that rises from it. */
internal fun DrawScope.drawBubbles(seconds: Float) {
    val ring = share(seconds, start = .15f, length = .15f) - share(seconds, start = 2.4f, length = .15f)
    if (ring > 0) {
        val handle = Ring + Offset(x = 1.8f, y = 1.4f)
        drawLine(color = Ink.copy(alpha = ring), start = RingHand, end = handle, strokeWidth = RING_PEN)
        drawCircle(color = Geranienrot.copy(alpha = ring), radius = 2.4f, center = Ring, style = Stroke(RING_PEN))
    }
    repeat(BUBBLES) { bubble ->
        val age = (seconds - FIRST_BUBBLE - bubble * BUBBLE_EVERY) / BUBBLE_SECONDS
        if (age > 0 && age < 1) {
            // They drift away from the face, to the side of the hand.
            val drift = 14f + bubble % 3 * 8
            val sway = 2 * sin((age * 2 + bubble * .4f) * PI.toFloat())
            val place = Ring + Offset(x = drift * age.pow(.6f) + sway * age, y = -38 * age.pow(1.4f))
            val radius = (3f + bubble % 3 * 1.3f) * share(age, start = 0f, length = .3f)
            drawBubble(place, radius, alpha = 1 - share(age, start = .85f, length = .15f))
        }
    }
}

private fun DrawScope.drawBubble(place: Offset, radius: Float, alpha: Float) {
    drawCircle(RautenWeiss.copy(alpha = alpha * .45f), radius = radius, center = place)
    val edge = Stroke(BUBBLE_PEN)
    drawCircle(color = Himmelblau.copy(alpha = alpha), radius = radius, center = place, style = edge)
    // The light that it mirrors.
    val light = place - Offset(x = radius, y = radius) * .4f
    drawCircle(RautenWeiss.copy(alpha = alpha), radius = radius * .24f, center = light)
}

/** The hand that holds the ring in front of the mouth. */
internal val RingHand = Offset(x = 34f, y = 38.5f)
private val Ring = Offset(x = 29f, y = 34f)
private val ConfettiColors = listOf(Geranienrot, Himmelblau, Senf, RautenWeiss)

private const val CONFETTI_AT = .15f
private const val CONFETTI = 18
private const val SCATTER = 7
private const val FALL = 38f
private const val RING_PEN = 1.2f
private const val BUBBLE_PEN = .7f
private const val BUBBLES = 8
private const val FIRST_BUBBLE = .35f
private const val BUBBLE_EVERY = .25f
private const val BUBBLE_SECONDS = 1.5f
