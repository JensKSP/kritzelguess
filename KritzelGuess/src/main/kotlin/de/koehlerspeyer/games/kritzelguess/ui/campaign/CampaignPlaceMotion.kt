/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui.campaign

import android.animation.ValueAnimator
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer

/** How long a drawing takes to land and be looked at before the finished stop is celebrated. */
internal const val LANDING_MS = 1_600L

/** A drawing that has just arrived drops into its place, and what to draw next waves. Nothing else moves. */
@Composable
internal fun Modifier.placeMotion(content: CampaignSceneContent, isWaving: Boolean): Modifier =
    when {
        !ValueAnimator.areAnimatorsEnabled() -> this
        content.isLanding -> landing()
        isWaving -> waving()
        else -> this
    }

@Composable
private fun Modifier.landing(): Modifier {
    // It stays where it is when Android recreates the screen.
    var hasLanded by rememberSaveable { mutableStateOf(false) }
    val height = remember { Animatable(if (hasLanded) 0f else 1f) }
    LaunchedEffect(height) {
        height.animateTo(0f, spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow))
        hasLanded = true
    }
    return graphicsLayer {
        transformOrigin = StandingOnTheGround
        translationY = -height.value * size.height * DROP_SHARE
        scaleX = 1 + height.value * DROP_GROWTH
        scaleY = scaleX
    }
}

@Composable
private fun Modifier.waving(): Modifier {
    val angle =
        rememberInfiniteTransition(label = "waving gap")
            .animateFloat(
                initialValue = 0f,
                targetValue = 0f,
                animationSpec =
                    infiniteRepeatable(
                        keyframes {
                            durationMillis = WAVE_EVERY_MS
                            0f at WAVE_START_MS
                            WAVE_DEGREES at WAVE_START_MS + WAVE_STEP_MS
                            WAVE_BACK_DEGREES at WAVE_START_MS + 2 * WAVE_STEP_MS
                            WAVE_DEGREES at WAVE_START_MS + 3 * WAVE_STEP_MS
                            0f at WAVE_START_MS + 4 * WAVE_STEP_MS
                        },
                    ),
                label = "waving gap",
            )
    return graphicsLayer {
        transformOrigin = StandingOnTheGround
        rotationZ = angle.value
    }
}

private val StandingOnTheGround = TransformOrigin(pivotFractionX = .5f, pivotFractionY = 1f)
private const val DROP_SHARE = .9f
private const val DROP_GROWTH = .5f
private const val WAVE_EVERY_MS = 3_000
private const val WAVE_START_MS = 1_600
private const val WAVE_STEP_MS = 180
private const val WAVE_DEGREES = 6f
private const val WAVE_BACK_DEGREES = -6f
