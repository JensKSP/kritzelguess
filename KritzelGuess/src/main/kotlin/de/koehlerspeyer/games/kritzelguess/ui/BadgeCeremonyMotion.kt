/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import de.koehlerspeyer.games.kritzelguess.game.CeremonyCue
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** How far this value has come through [range]: 0 at its start or before, 1 at its end or after. */
internal fun Float.progressIn(range: ClosedFloatingPointRange<Float>): Float =
    ((this - range.start) / (range.endInclusive - range.start)).coerceIn(0f..1f)

// The sketch gives way to the colour at once, or fades out with reduced motion.
internal fun CeremonyCue.sketchAlpha(ms: Float, isReduced: Boolean): Float =
    if (isReduced) {
        1f - ms.progressIn(colorMs.toFloat()..colorMs + FADE_MS)
    } else {
        before(ms, colorMs)
    }

// The coloured pin shows from the first hit until it lifts off, when the flying copy takes over. With reduced motion it
// fades in and then fades out while the hat's copy fades in.
internal fun CeremonyCue.colouredAlpha(ms: Float, isReduced: Boolean): Float {
    val fadeIn = if (isReduced) FADE_MS else 1f
    val shown = ms.progressIn(colorMs.toFloat()..colorMs + fadeIn)
    val leaving = if (isReduced) ms.progressIn(liftMs.toFloat()..landMs.toFloat()) else 1f - before(ms, liftMs)
    return shown * (1f - leaving)
}

// How far the pin still swells from the first hit's pop: 1 at the hit, 0 after it.
internal fun CeremonyCue.pop(ms: Float, isReduced: Boolean): Float =
    if (isReduced) 0f else 1f - ms.progressIn(colorMs.toFloat()..colorMs + POP_MS)

// 1 before [at], 0 from it on.
private fun before(ms: Float, at: Long): Float = if (ms < at) 1f else 0f

/** The pin's way from the stage to its slot on the hat at [share] of the flight: a short hop up, then down. */
internal fun flightPosition(from: Offset, to: Offset, share: Float, hop: Float): Offset {
    val eased = easeInOut(share)
    val lift = sin(share * PI.toFloat()) * hop
    return Offset(x = from.x + (to.x - from.x) * eased, y = from.y + (to.y - from.y) * eased - lift)
}

internal fun easeInOut(share: Float): Float = (1 - cos(share.coerceIn(0f..1f) * PI.toFloat())) / 2

/** Where the flight starts and ends, in the ceremony screen's coordinates, as laid out. */
@Stable
internal class FlightPoints {
    var stage by mutableStateOf<Rect?>(null)
    var hatOrigin by mutableStateOf<Offset?>(null)
    var hatWidth by mutableFloatStateOf(0f)

    /** Where the current pin lands: its slot on the hat once it wears the pin. */
    fun landing(scene: CeremonyScene): Offset? {
        val origin = hatOrigin ?: return null
        val pin = scene.ceremony.pins[scene.step.pin]
        val worn = scene.hatStandings(landed = scene.step.pin + 1)
        return hatPinCenter(worn, pin.level.badge, hatWidth)?.plus(origin)
    }
}

internal fun Modifier.reportHat(flight: FlightPoints): Modifier = onGloballyPositioned { hat ->
    flight.hatOrigin = hat.positionInRoot()
    flight.hatWidth = hat.size.width.toFloat()
}

private const val FADE_MS = 300f
private const val POP_MS = 350f
