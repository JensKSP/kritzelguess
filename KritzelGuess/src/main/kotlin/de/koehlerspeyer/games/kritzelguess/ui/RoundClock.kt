/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui

import android.animation.ValueAnimator
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import de.koehlerspeyer.games.kritzelguess.R
import de.koehlerspeyer.games.kritzelguess.game.GameState
import de.koehlerspeyer.games.kritzelguess.ui.theme.Geranienrot
import de.koehlerspeyer.games.kritzelguess.ui.theme.Ink
import de.koehlerspeyer.games.kritzelguess.ui.theme.RautenWeiss
import de.koehlerspeyer.games.kritzelguess.ui.theme.Senf

private const val TIMER_TILT_DEGREES = 2f
private const val PULSE_SCALE = 1.14f
private const val PULSE_UP_MS = 110
private const val PULSE_DOWN_MS = 320

// No second shown yet: the clock was just composed.
private const val UNSEEN_SECOND = -1

/**
 * The round's clock: a mustard sticker in both themes, because it is the one thing to find at a glance. In the last
 * seconds it turns red and pulses with each tick. With animations turned off in the system settings it turns red
 * without moving. Screen readers then also hear that time is almost up, once, wherever the player's focus is.
 */
@Composable
internal fun RoundClock(state: GameState, modifier: Modifier = Modifier) {
    val seconds = finalSecondsLeft(state)
    val isFinal = seconds != null
    val isMotion = ValueAnimator.areAnimatorsEnabled()
    val pulse = rememberTickPulse(seconds = seconds, isPaused = state.isPaused, isMotion = isMotion)
    // Both colors switch at once: fading dark digits to white over mustard turning red would pass through equal
    // brightness, which leaves the digits unreadable just as the warning begins.
    val container = if (isFinal) Geranienrot else Senf
    val content = if (isFinal) RautenWeiss else Ink
    val runningOut = stringResource(R.string.timer_running_out)
    Surface(
        modifier =
            modifier
                .graphicsLayer {
                    scaleX = pulse.value
                    scaleY = pulse.value
                }
                .rotate(TIMER_TILT_DEGREES)
                .testTag("fullscreen_time"),
        color = container,
        contentColor = content,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(2.dp, Ink),
    ) {
        ClockDigitsWithWarning(time = timeText(state.roundTimeLeftMs), warning = runningOut.takeIf { isFinal })
    }
}

@Composable
private fun ClockDigitsWithWarning(time: String, warning: String?) {
    Box {
        // The warning is a live region of its own: the digits change every second, and a live region there would
        // speak each one. It lies behind the digits, so touching the clock still reads the time.
        Box(
            Modifier.matchParentSize().testTag("timer_warning").semantics {
                liveRegion = LiveRegionMode.Polite
                if (warning != null) contentDescription = warning
            },
        )
        // A fixed minimum width keeps the prompt from shifting as the digits count down.
        Text(
            text = time,
            modifier =
                Modifier.widthIn(min = 96.dp).padding(12.dp).testTag("timer").semantics {
                    if (warning != null) stateDescription = warning
                },
            style = MaterialTheme.typography.titleLarge.copy(fontFeatureSettings = "tnum"),
            textAlign = TextAlign.Center,
        )
    }
}

// One pulse each time this clock sees a new one of the last seconds while the round runs, so a second never pulses
// twice. A clock composed anew, as when a rotation switches the layout, starts from the second it shows without
// pulsing. A second that begins during a pause pulses when the round resumes.
@Composable
private fun rememberTickPulse(
    seconds: Int?,
    isPaused: Boolean,
    isMotion: Boolean,
): Animatable<Float, AnimationVector1D> {
    val pulse = remember { Animatable(1f) }
    var shownSecond by remember { mutableStateOf<Int?>(UNSEEN_SECOND) }
    LaunchedEffect(key1 = seconds, key2 = isPaused, key3 = isMotion) {
        pulse.snapTo(1f)
        when {
            shownSecond == UNSEEN_SECOND || seconds == null -> {
                shownSecond = seconds
            }
            seconds != shownSecond && !isPaused -> {
                shownSecond = seconds
                if (isMotion) {
                    pulse.animateTo(PULSE_SCALE, tween(PULSE_UP_MS, easing = FastOutSlowInEasing))
                    pulse.animateTo(1f, tween(PULSE_DOWN_MS, easing = FastOutSlowInEasing))
                }
            }
        }
    }
    return pulse
}
