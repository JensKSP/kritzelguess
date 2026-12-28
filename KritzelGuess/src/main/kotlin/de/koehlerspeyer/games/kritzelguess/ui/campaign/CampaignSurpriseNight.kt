/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui.campaign

import androidx.compose.animation.core.EaseOutCubic
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import de.koehlerspeyer.games.kritzelguess.ui.theme.Ink
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

// The surprises in the dark: fireflies and eyes in the forest, and fireworks above the castle.

/** Night falls over the forest. Somebody friendly looks out of every bush. */
internal fun DrawScope.drawForestNight(moment: SurpriseMoment) {
    val layout = moment.layout
    val night = moment.shown(from = 0f, until = SURPRISE_SECONDS, fade = .9f)
    drawDusk(night * FOREST_DARK)
    Stars.forEach { star ->
        val twinkle = .7f + .3f * sin(moment.seconds * 4 + star.phase)
        drawCircle(
            color = StarLight.copy(alpha = night * twinkle),
            radius = (.8f + star.speed) * layout.unit,
            center = layout.point(x = star.x, y = star.y * SKY),
        )
    }
    Fireflies.forEach { fly -> drawFirefly(fly, moment, night) }
    layout.arrangement.items
        .filter { it.painting in HidingPlaces }
        .forEachIndexed { index, item ->
            val eyes = layout.point(x = item.x, y = item.ground) - Offset(x = 0f, y = EYES_UP * item.size * layout.unit)
            val isBlinking = (moment.seconds + index * .7f) % BLINK_EVERY < BLINK
            val open = moment.shown(from = 1.1f + index * .3f, until = 6.4f, fade = .25f)
            drawEyes(eyes, unit = layout.unit, open = if (isBlinking) 0f else open)
        }
}

private fun DrawScope.drawFirefly(fly: Spark, moment: SurpriseMoment, night: Float) {
    val layout = moment.layout
    val turn = moment.seconds * (.6f + fly.speed) + fly.phase
    val middle = layout.point(x = fly.x, y = MEADOW + fly.y * (1 - MEADOW))
    val place = middle + Offset(x = sin(turn) * FLIGHT, y = sin(turn * 2) * FLIGHT / 2) * layout.unit
    val glow = night * (.65f + .35f * sin(turn * 3))
    Halo.forEach { (radius, alpha) ->
        drawCircle(FireflyLight.copy(alpha = glow * alpha), radius = radius * layout.unit, center = place)
    }
}

private fun DrawScope.drawEyes(middle: Offset, unit: Float, open: Float) {
    if (open == 0f) return
    listOf(-EYE_ASIDE, EYE_ASIDE).forEach { aside ->
        val eye = middle + Offset(x = aside * unit, y = 0f)
        listOf(EYE to EyeLight, EYE / 2 to Ink).forEach { (radius, color) ->
            val size = Size(width = 2 * radius * unit, height = 2 * radius * unit * open)
            drawOval(color, topLeft = eye - Offset(x = size.width / 2, y = size.height / 2), size = size)
        }
    }
}

/** It gets dark, the windows light up, and one rocket after the other bursts above the towers. */
internal fun DrawScope.drawFireworks(moment: SurpriseMoment) {
    val layout = moment.layout
    val night = moment.shown(from = 0f, until = SURPRISE_SECONDS, fade = .9f)
    drawDusk(night * CASTLE_DARK)
    layout.arrangement.items
        .filter { it.painting === GreatCastle }
        .forEach { castle ->
            inUnitsOf(castle, layout) {
                CastleWindows.forEachIndexed { index, (middle, size) ->
                    val light = minOf(a = night, b = moment.since(start = .5f + index * .1f, length = .2f))
                    val corner = middle - Offset(x = size.width / 2, y = size.height / 2)
                    drawRect(WindowLight.copy(alpha = light), topLeft = corner, size = size)
                }
            }
        }
    Rockets.forEachIndexed { index, place ->
        val since = moment.seconds - FIRST_ROCKET - index * ROCKET_EVERY
        val color = RocketColors[index % RocketColors.size]
        if (since > 0 && since < RISE + BURST) {
            drawRocket(
                top = layout.point(x = place.x, y = place.y),
                since = since,
                color = color,
                unit = layout.unit,
            )
        }
    }
}

private fun DrawScope.drawRocket(top: Offset, since: Float, color: Color, unit: Float) {
    if (since < RISE) {
        val below = (1 - EaseOutCubic.transform(since / RISE)) * ROCKET_WAY * unit
        val head = top + Offset(x = 0f, y = below)
        val tail = head + Offset(x = 0f, y = TAIL * unit)
        drawLine(
            color = color.copy(alpha = .8f),
            start = head,
            end = tail,
            strokeWidth = 2.4f * unit,
            cap = StrokeCap.Round,
        )
        return
    }
    val age = (since - RISE) / BURST
    val spread = EaseOutCubic.transform(age) * SPREAD * unit
    val light = color.copy(alpha = minOf(a = 1f, b = 2 * (1 - age)))
    val fallen = top + Offset(x = 0f, y = age * age * FALL * unit)
    repeat(RAYS) { ray ->
        val angle = 2 * PI.toFloat() * ray / RAYS
        val way = Offset(x = cos(angle), y = sin(angle)) * spread
        drawLine(
            color = light,
            start = fallen + way * (.3f + .4f * age),
            end = fallen + way * .86f,
            strokeWidth = 2f * unit,
            cap = StrokeCap.Round,
        )
        drawCircle(light, radius = 2.8f * unit, center = fallen + way)
    }
}

/** A point of light. [x] and [y] are shares of the part of the picture where it lives. */
private data class Spark(val x: Float, val y: Float, val speed: Float, val phase: Float)

private fun sparks(seed: Int, count: Int) =
    Random(seed).run {
        List(count) { Spark(x = nextFloat(), y = nextFloat(), speed = nextFloat(), phase = nextFloat() * 6f) }
    }

private val Stars = sparks(seed = 7, count = 55)
private val Fireflies = sparks(seed = 11, count = 30)
private val HidingPlaces by lazy { setOf(Fir, Bush, Thicket) }
private val Halo = listOf(10f to .16f, 6f to .28f, 2.4f to 1f)

// Their middles in the units of the castle, with their sizes.
private val CastleWindows =
    listOf(
        Offset(x = 0f, y = -86.5f) to Size(width = 4.8f, height = 11f),
        Offset(x = -26.5f, y = -67.5f) to Size(width = 4.4f, height = 9f),
        Offset(x = 26.5f, y = -67.5f) to Size(width = 4.4f, height = 9f),
        Offset(x = 0f, y = -64.5f) to Size(width = 4.8f, height = 11f),
        Offset(x = -49.5f, y = -51.5f) to Size(width = 4.4f, height = 9f),
        Offset(x = 49.5f, y = -51.5f) to Size(width = 4.4f, height = 9f),
        Offset(x = -30f, y = -28.5f) to Size(width = 8f, height = 11f),
        Offset(x = 30f, y = -28.5f) to Size(width = 8f, height = 11f),
    )

private val Rockets =
    listOf(
        Offset(x = .24f, y = .24f),
        Offset(x = .68f, y = .2f),
        Offset(x = .45f, y = .29f),
        Offset(x = .85f, y = .27f),
        Offset(x = .14f, y = .3f),
        Offset(x = .58f, y = .23f),
        Offset(x = .33f, y = .2f),
        Offset(x = .78f, y = .31f),
        Offset(x = .5f, y = .21f),
        Offset(x = .2f, y = .26f),
        Offset(x = .7f, y = .3f),
        Offset(x = .4f, y = .22f),
        Offset(x = .88f, y = .2f),
        Offset(x = .3f, y = .29f),
        Offset(x = .6f, y = .19f),
    )
private val RocketColors =
    listOf(Color(0xFFFF6B6B), Color(0xFFFFD75A), Color(0xFF6EBEFF), Color(0xFF96EB8C), Color(0xFFFF96DC))

private val StarLight = Color(0xFFFFFADC)
private val FireflyLight = Color(0xFFFFEB78)
private val EyeLight = Color(0xFFFFF08C)
private const val FOREST_DARK = .62f
private const val CASTLE_DARK = .55f
private const val SKY = .27f
private const val MEADOW = .47f
private const val BLINK_EVERY = 2.1f
private const val BLINK = .17f
private const val FIRST_ROCKET = .5f
private const val ROCKET_EVERY = .3f
private const val RISE = .4f
private const val BURST = 1.3f
private const val RAYS = 14

// In units of the scene.
private const val FLIGHT = 16f
private const val EYES_UP = .22f
private const val EYE = 4.2f
private const val EYE_ASIDE = 6f
private const val ROCKET_WAY = 90f
private const val TAIL = 14f
private const val SPREAD = 48f
private const val FALL = 14f
