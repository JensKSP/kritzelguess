/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui.campaign

import android.animation.ValueAnimator
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.EaseInOutCubic
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.lerp
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import de.koehlerspeyer.games.kritzelguess.R
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlinx.coroutines.delay

/**
 * What the robot does when somebody touches it. It takes [seconds]. Without animations it shows as it is at [still]
 * seconds.
 */
internal enum class RobotGreeting(
    val seconds: Float,
    val still: Float,
    val pose: (Float) -> RobotPose,
    val extras: DrawScope.(Float) -> Unit = {},
) {
    /** It takes off its hat and bows. */
    Hat(seconds = 2.2f, still = 1.1f, pose = ::hatPose),

    /** It jumps for joy, and confetti flies. */
    Joy(seconds = 2.4f, still = .75f, pose = ::joyPose, extras = { drawConfetti(it) }),

    /** It blows bubbles. */
    Bubbles(seconds = 3.6f, still = 1.9f, pose = ::bubblesPose, extras = { drawBubbles(it) }),

    /** It spins around twice. */
    Spin(seconds = 1.7f, still = 1.45f, pose = ::spinPose),
}

/** The robot in a scene. Screen readers hear its [words]. Every touch brings the next greeting. */
@Composable
internal fun GreetingRobot(height: Dp, words: String, modifier: Modifier = Modifier) {
    var turn by rememberSaveable { mutableIntStateOf(0) }
    var isGreeting by remember { mutableStateOf(false) }
    val clock = remember { Animatable(0f) }
    val greeting = RobotGreeting.entries[turn % RobotGreeting.entries.size]
    LaunchedEffect(isGreeting) {
        if (isGreeting) {
            if (ValueAnimator.areAnimatorsEnabled()) {
                clock.animateTo(greeting.seconds, tween((greeting.seconds * SECOND_MS).toInt(), easing = LinearEasing))
            } else {
                clock.snapTo(greeting.still)
                delay(STILL_MS)
            }
            clock.snapTo(0f)
            turn++
            isGreeting = false
        }
    }
    val hello = stringResource(R.string.campaign_robot_hello)
    val answer = stringResource(R.string.campaign_robot_answer)
    Box(
        modifier
            .testTag("journey_request")
            .semantics {
                contentDescription = words
                liveRegion = LiveRegionMode.Polite
                if (isGreeting) stateDescription = answer
            }
            .clickable(
                interactionSource = null,
                // A mark under the finger would only cover the robot.
                indication = null,
                onClickLabel = hello,
                role = Role.Button,
            ) {
                isGreeting = true
            }
            .defaultMinSize(minWidth = FingerSize, minHeight = FingerSize),
        contentAlignment = Alignment.Center,
    ) {
        StandingRobot(
            height = height,
            extras = { if (clock.value > 0) greeting.extras(this, clock.value) },
            pose = { greeting.pose(clock.value) },
        )
    }
}

private fun hatPose(seconds: Float): RobotPose {
    val reach = share(seconds, start = 0f, length = .3f) - share(seconds, start = 1.9f, length = .3f)
    val lift = share(seconds, start = .3f, length = .45f) - share(seconds, start = 1.45f, length = .45f)
    val hat = Offset(x = 4f, y = -13f) * lift
    return RobotPose(
        hand = lerp(start = RaisedHand, stop = Brim, fraction = reach) + hat,
        hat = hat,
        hatTilt = 22 * lift,
        lean = -8 * lift,
    )
}

private fun joyPose(seconds: Float): RobotPose {
    val joy = share(seconds, start = 0f, length = .2f) - share(seconds, start = 2.1f, length = .3f)
    val beat = seconds * HOPS_PER_SECOND * PI.toFloat()
    return RobotPose(
        hand = RaisedHand + Offset(x = 2 * sin(2 * beat), y = -5f) * joy,
        otherHand = joy * (1 + .2f * sin(2 * beat)),
        hop = joy * 8 * abs(sin(beat)),
        lean = joy * 4 * sin(beat),
    )
}

// The hand holds the ring for the bubbles in front of the mouth.
private fun bubblesPose(seconds: Float): RobotPose {
    val reach = share(seconds, start = 0f, length = .3f) - share(seconds, start = 2.4f, length = .4f)
    return RobotPose(hand = lerp(start = RaisedHand, stop = RingHand, fraction = reach))
}

private fun spinPose(seconds: Float): RobotPose {
    val turned = share(seconds, start = 0f, length = 1.4f)
    val width = cos(2 * SPINS * PI.toFloat() * turned)
    val joy = share(seconds, start = 0f, length = .2f) - share(seconds, start = 1.4f, length = .3f)
    return RobotPose(
        otherHand = joy,
        hop = 5 * sin(PI.toFloat() * turned),
        // From the side it is thin, but it never disappears.
        width = if (abs(width) < THINNEST) THINNEST else width,
    )
}

/** How much of something has happened, from 0 to 1, that begins at [start] and takes [length] seconds. */
internal fun share(seconds: Float, start: Float, length: Float) =
    EaseInOutCubic.transform(((seconds - start) / length).coerceIn(minimumValue = 0f, maximumValue = 1f))

private val FingerSize = 48.dp

private const val SECOND_MS = 1_000
private const val STILL_MS = 2_000L
private const val HOPS_PER_SECOND = 2f
private const val SPINS = 2
private const val THINNEST = .12f
