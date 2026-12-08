/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import de.koehlerspeyer.games.kritzelguess.ui.theme.Ink
import de.koehlerspeyer.games.kritzelguess.ui.theme.Senf
import kotlin.math.PI
import kotlin.math.sin

/** A lad in Lederhosen doing the Schuhplattler: he hops and slaps one shoe, then turns and slaps the other. */
@Composable
internal fun Schuhplattler(modifier: Modifier = Modifier, height: Dp = 64.dp) {
    val beat by
        rememberInfiniteTransition(label = "schuhplattler")
            .animateFloat(
                initialValue = 0f,
                targetValue = 2f,
                animationSpec = infiniteRepeatable(tween(durationMillis = 2 * SLAP_MS, easing = LinearEasing)),
                label = "beat",
            )
    DancerCanvas(modifier, height) {
        // Every beat is one hop; he lands facing the other way to slap the other shoe.
        val hop = sin(PI.toFloat() * (beat % 1f)) * HOP
        translate(top = -hop) {
            scale(scaleX = if (beat < 1f) 1f else -1f, scaleY = 1f, pivot = Offset(x = DOODLE_UNITS / 2, y = 0f)) {
                Lad.forEach { drawLayer(it) }
            }
        }
    }
}

/** A lass in a Dirndl swaying to the music, braids flying. */
@Composable
internal fun DirndlDancer(modifier: Modifier = Modifier, height: Dp = 64.dp) {
    val sway by
        rememberInfiniteTransition(label = "dirndl")
            .animateFloat(
                initialValue = -1f,
                targetValue = 1f,
                animationSpec =
                    infiniteRepeatable(
                        tween(durationMillis = SWAY_MS, easing = FastOutSlowInEasing),
                        RepeatMode.Reverse,
                    ),
                label = "sway",
            )
    DancerCanvas(modifier, height) {
        rotate(degrees = sway * SWAY_DEGREES, pivot = Offset(x = DOODLE_UNITS / 2, y = FEET)) {
            Lass.forEach { drawLayer(it) }
        }
    }
}

// Scales the 48 × 60-unit figure box to the canvas, centred horizontally.
@Composable
private fun DancerCanvas(modifier: Modifier, height: Dp, pose: DrawScope.() -> Unit) {
    Canvas(modifier.size(width = height * DOODLE_UNITS / FIGURE_HEIGHT, height = height)) {
        val unit = size.height / FIGURE_HEIGHT
        translate(left = (size.width - DOODLE_UNITS * unit) / 2) { scale(scale = unit, pivot = Offset.Zero) { pose() } }
    }
}

private fun shape(path: String, fill: Color) = DoodleLayer(path, fill = fill, pen = Edge)

private fun line(path: String, width: Float, color: Color = Ink) = DoodleLayer(path, pen = DoodlePen(width, color))

private val Lad: List<DoodleLayer> by lazy {
    // The waving arm behind the body, then the standing leg, the raised leg with its shoe and the body on top.
    limb("M19.6,20.6 L15.2,16.4", SLEEVE, Color.White) +
        limb("M15.2,16.4 L13.4,11", ARM, Skin) +
        shape("M11.6,10.4 A1.7,1.7 0 1,0 15,10.4 A1.7,1.7 0 1,0 11.6,10.4 Z", Skin) +
        limb("M21.6,36 L21.6,43", LEG, Skin) +
        limb("M21.6,42.6 L21.6,50.8", LEG, Color.White) +
        line("M19.8,43 L23.4,43", TRIM, HatGreen) +
        shape("M17.8,53.4 C17.8,51.2 19.8,50.4 21.6,50.4 C23.4,50.4 24.8,51.4 24.8,53.4 Z", Coal) +
        limb("M31.4,37.4 L34.4,35", LEG, Skin) +
        limb("M34.2,35.2 L37.4,32", LEG, Color.White) +
        line("M37.4,30.6 L35.8,32.4", TRIM, HatGreen) +
        shape(
            "M36.2,32.6 C35.6,30 37.2,27.8 39.4,27.4 C41.6,27 42.8,28.4 42.2,30.4 C41.6,32.2 38.8,33.4 36.2,32.6 Z",
            Coal,
        ) +
        shape(
            "M20,29.4 L28,29.4 C29.4,31.4 31.4,33.6 33,35.2 L30.6,38.4 C28.8,37 26.6,35.6 24.6,34.6 L23.8,37 " +
                "L19.4,37 Z",
            Leather,
        ) +
        line("M21.4,31.4 L26.6,31.4", STITCH, Senf) +
        shape("M19.2,19 C21,18.2 27,18.2 28.8,19 L28.2,29.6 L19.8,29.6 Z", Color.White) +
        line("M21.4,19 L21.8,29.4 M26.6,19 L26.2,29.4", STRAP, Leather) +
        line("M21.5,23.2 L26.5,23.2", CHEST_BAR, Leather) +
        line("M23.2,23.2 L24.8,23.2", DETAIL, Senf) +
        limb("M28.4,20.6 L32.6,25.4", SLEEVE, Color.White) +
        limb("M32.6,25.4 L36.8,30", ARM, Skin) +
        shape("M35.7,30.6 A1.7,1.7 0 1,0 39.1,30.6 A1.7,1.7 0 1,0 35.7,30.6 Z", Skin) +
        shape("M19.6,13.6 A4.4,4.4 0 1,0 28.4,13.6 A4.4,4.4 0 1,0 19.6,13.6 Z", Skin) +
        line("M22.5,13.4 L22.55,13.4 M25.45,13.4 L25.5,13.4", EYE) +
        line("M22.4,15.4 Q24,16.8 25.6,15.4", DETAIL) +
        shape("M17,9.6 C19,8.4 29,8.4 31,9.6 C29,10.9 19,10.9 17,9.6 Z", HatGreen) +
        shape("M27.4,5.8 C27.8,3.4 29.4,1.6 31.4,1.2 C31,3.2 29.6,4.8 28.4,6.2 Z", GamsGrey) +
        shape("M19.8,9.2 L20.8,4.8 C22.4,3.8 25.6,3.8 27.2,4.8 L28.2,9.2 Z", HatGreen) +
        line("M20.3,7.6 L27.7,7.6", TRIM, HatBand) +
        // Three strokes where the hand meets the shoe.
        line("M33.6,24.6 L34.6,23 M36.6,24.2 L36.4,22.4 M39.4,25.4 L40.4,24", DETAIL)
}

private val Lass: List<DoodleLayer> by lazy {
    // Flying braids and the arm raised for the twirl behind, then stockings, skirt, apron and bodice.
    limb("M19.8,14.2 C17.6,15.4 15.4,15.8 13.4,15.2", BRAID, Hair) +
        limb("M28.2,14.2 C30.4,15.4 32.6,15.8 34.6,15.2", BRAID, Hair) +
        shape("M11.8,15.1 A1.2,1.2 0 1,0 14.2,15.1 A1.2,1.2 0 1,0 11.8,15.1 Z", BowRed) +
        shape("M33.8,15.1 A1.2,1.2 0 1,0 36.2,15.1 A1.2,1.2 0 1,0 33.8,15.1 Z", BowRed) +
        limb("M28.4,20.6 L32.4,14.4", SLEEVE, Color.White) +
        limb("M32.4,14.4 L30,7.8", ARM, Skin) +
        shape("M28,7.2 A1.6,1.6 0 1,0 31.2,7.2 A1.6,1.6 0 1,0 28,7.2 Z", Skin) +
        limb("M21.6,46 L21.4,52.6", STOCKING, Color.White) +
        limb("M26.4,46 L26.6,52.6", STOCKING, Color.White) +
        shape("M18.5,53.6 A2.4,1.3 0 1,0 23.3,53.6 A2.4,1.3 0 1,0 18.5,53.6 Z", Coal) +
        shape("M24.7,53.6 A2.4,1.3 0 1,0 29.5,53.6 A2.4,1.3 0 1,0 24.7,53.6 Z", Coal) +
        shape(
            "M21,27.6 L27,27.6 C30,34 34,40 37.6,46 Q34.2,48.2 30.8,46.6 Q27.4,48.6 24,46.8 Q20.6,48.6 17.2,46.6 " +
                "Q13.8,48.2 10.4,46 C14,40 18,34 21,27.6 Z",
            SkirtBlue,
        ) +
        line("M12.6,42.8 Q24,45.6 35.4,42.8", TRIM, Senf) +
        shape("M21.6,28 L26.4,28 L28.6,42.4 Q24,44 19.4,42.4 Z", Color.White) +
        shape("M20.2,19 C22,18.4 26,18.4 27.8,19 L27,28 L21,28 Z", BowRed) +
        shape("M21.6,19 C22.4,22.4 25.6,22.4 26.4,19 Z", Color.White) +
        line("M22.6,23.2 L25.4,24.2 L22.6,25.2 L25.4,26.2", STITCH, Color.White) +
        line("M20.8,28 L27.2,28", TRIM, Color.White) +
        // The apron bow on her left.
        DoodleLayer("M27.2,28.2 L29.8,26.6 L29.8,29.8 Z M27.2,28.2 L28.2,31.6", Color.White, DoodlePen(DETAIL)) +
        shape("M16.9,20.2 A2.5,2.5 0 1,0 21.9,20.2 A2.5,2.5 0 1,0 16.9,20.2 Z", Color.White) +
        limb("M18.2,21.8 L15.6,25 L19.4,27.2", ARM, Skin) +
        shape("M26.1,20.2 A2.5,2.5 0 1,0 31.1,20.2 A2.5,2.5 0 1,0 26.1,20.2 Z", Color.White) +
        shape("M19.6,12.6 A4.4,4.4 0 1,0 28.4,12.6 A4.4,4.4 0 1,0 19.6,12.6 Z", Skin) +
        line("M22.5,12.6 L22.55,12.6 M25.45,12.6 L25.5,12.6", EYE) +
        line("M22.4,14.6 Q24,16 25.6,14.6", DETAIL) +
        line("M21.1,14.6 L21.3,14.6 M26.7,14.6 L26.9,14.6", CHEEK, Blush) +
        shape(
            "M19.6,12.8 C19.4,9 21.6,7.6 24,7.6 C26.4,7.6 28.6,9 28.4,12.8 C27,10.8 25.4,10.4 24,9.8 " +
                "C22.6,10.4 21,10.8 19.6,12.8 Z",
            Hair,
        ) +
        shape("M26.3,8.8 A1.3,1.3 0 1,0 28.9,8.8 A1.3,1.3 0 1,0 26.3,8.8 Z", BowRed) +
        line("M27.55,8.8 L27.65,8.8", DETAIL, Senf)
}

private const val FIGURE_HEIGHT = 60f
private const val FEET = 54f
private const val SLAP_MS = 520
private const val SWAY_MS = 900
private const val HOP = 2.4f
private const val SWAY_DEGREES = 7f
private const val SLEEVE = 3f
private const val ARM = 2.2f
private const val LEG = 3.2f
private const val STOCKING = 2.8f
private const val BRAID = 2.4f
private const val TRIM = 1.4f
private const val STRAP = 1.6f
private const val CHEST_BAR = 2f
private const val STITCH = 0.7f
private const val DETAIL = 0.9f
private const val EYE = 1.1f
private const val CHEEK = 1.6f
private val Edge = DoodlePen(1.2f)

private val Skin = Color(0xFFF3CFA8)
private val Leather = Color(0xFF7A4A2A)
private val Hair = Color(0xFF8B5A2B)
private val SkirtBlue = Color(0xFF5B9BD5)
private val Blush = Color(0xFFF2A1A1)
