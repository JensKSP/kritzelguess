/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui.campaign

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.util.lerp
import de.koehlerspeyer.games.kritzelguess.ui.theme.RautenWeiss

/** The light in a scene. [used] is the part of the day that is over: 0 in the morning and 1 once the sun has set. */
internal class SceneLight(private val used: Float) {
    val isNight = used >= 1

    // The first half of the day looks the same. Then the evening comes slowly.
    private val evening = ((used - AFTERNOON) / (1 - AFTERNOON)).coerceIn(minimumValue = 0f, maximumValue = 1f)

    val sky = if (isNight) NightSky else lerp(start = DaySky, stop = EveningSky, fraction = evening)
    private val tint = if (isNight) Moonlight else lerp(start = Color.White, stop = EveningSun, fraction = evening)

    /** The sun sinks from its place in the painting to the mountains. */
    fun sunGround(noon: Float) = lerp(start = noon, stop = SUN_LOW, fraction = used)

    /** Colours everything painted so far. The player's drawings come later and keep their ink. */
    fun DrawScope.drawTint() = drawRect(tint, blendMode = BlendMode.Multiply)

    fun DrawScope.drawNightSky(unit: Float) {
        drawMoon(Offset(x = size.width * MOON_X, y = size.height * MOON_Y), radius = MOON_RADIUS * unit)
        Stars.forEach { (x, y) ->
            val center = Offset(x = size.width * x, y = size.height * y)
            drawCircle(RautenWeiss, radius = STAR_RADIUS * unit, center = center)
        }
    }
}

internal val DaySky = Color(0xFFCFE6F7)
internal val EveningSky = Color(0xFFF7B98B)
internal val NightSky = Color(0xFF2E3D6B)
private val EveningSun = Color(0xFFFFDDB8)
private val Moonlight = Color(0xFF8C99CC)

private const val AFTERNOON = .4f
private const val SUN_LOW = .21f
private const val MOON_X = .42f
private const val MOON_Y = .075f

// In units of the scene.
private const val MOON_RADIUS = 15f
private const val STAR_RADIUS = 1.3f

private val Stars =
    listOf(.06f to .05f, .13f to .11f, .27f to .03f, .33f to .09f, .51f to .03f) +
        listOf(.58f to .1f, .7f to .04f, .8f to .09f, .9f to .03f, .96f to .1f)
