/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui.campaign

import android.animation.ValueAnimator
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.zIndex
import de.koehlerspeyer.games.kritzelguess.game.campaign.CampaignUiState
import de.koehlerspeyer.games.kritzelguess.game.campaign.isSurpriseDue
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin
import kotlinx.coroutines.delay

/** The surprise that the last drawing has brought, from its landing until all is as before. */
internal class SurpriseRun(private val clock: State<Float>) {
    /** How long it has been running. Read it only while drawing, because it changes with every frame. */
    val seconds
        get() = clock.value
}

/** Starts the surprise once the drawing for it has landed. It runs once, also when Android recreates the screen. */
@Composable
internal fun rememberSurprise(state: CampaignUiState): SurpriseRun? {
    val due = state.landedPlaceId.takeIf { state.isSurpriseDue }
    var seen by rememberSaveable { mutableStateOf<String?>(null) }
    val clock = remember(due) { Animatable(0f) }
    LaunchedEffect(due) {
        if (due != null && due != seen) {
            if (ValueAnimator.areAnimatorsEnabled()) {
                delay(LANDING_MS)
                clock.animateTo(SURPRISE_SECONDS, tween(SURPRISE_MS, easing = LinearEasing))
            } else {
                // Without animations it shows as a picture.
                clock.snapTo(STILL_AT_SECONDS)
                delay(STILL_MS)
            }
        }
        seen = due
    }
    return remember(key1 = due, key2 = seen) { if (due == null || due == seen) null else SurpriseRun(clock.asState()) }
}

/** A surprise at one moment, for the painters of the scenes. */
internal class SurpriseMoment(val layout: SceneLayout, val seconds: Float) {
    /** From 0 to 1 within [length] seconds, beginning at [start]. */
    fun since(start: Float, length: Float) = ((seconds - start) / length).coerceIn(minimumValue = 0f, maximumValue = 1f)

    /** 1 while something is there and 0 before and after. It takes [fade] seconds to come and to go. */
    fun shown(from: Float, until: Float, fade: Float) =
        minOf(a = since(start = from, length = fade), b = 1 - since(start = until - fade, length = fade))
}

/** What happens in one of the pictures: something [behind] the player's drawings and something [inFront] of them. */
private data class SceneSurprise(
    val behind: DrawScope.(SurpriseMoment) -> Unit = {},
    val inFront: DrawScope.(SurpriseMoment) -> Unit = {},
)

private val Surprises =
    mapOf(
        "farm" to SceneSurprise(behind = { drawFlowers(it) }, inFront = { drawShower(it) }),
        "village" to SceneSurprise(behind = { drawVillagers(it) }, inFront = { drawVillageMusic(it) }),
        "clothes" to SceneSurprise(inFront = { drawShopMusic(it) }),
        "forest" to SceneSurprise(inFront = { drawForestNight(it) }),
        "lake" to SceneSurprise(behind = { drawLakeMonster(it) }),
        "castle" to SceneSurprise(inFront = { drawFireworks(it) }),
    )

/** One half of the surprise at [stopId]. The one [isInFront] covers the whole picture with its signs. */
@Composable
internal fun SurpriseLayer(run: SurpriseRun, stopId: String, layout: SceneLayout, isInFront: Boolean) {
    val surprise = Surprises[stopId] ?: return
    val paint = if (isInFront) surprise.inFront else surprise.behind
    val place = if (isInFront) Modifier.zIndex(FRONT * layout.size.height).testTag("journey_surprise") else Modifier
    Canvas(place.fillMaxSize()) {
        if (run.seconds > 0) paint(SurpriseMoment(layout, run.seconds))
    }
}

/** The clothes in the shop dance on the floor of their [room], each [turn] a little later than the one before. */
internal fun Modifier.dancing(run: SurpriseRun?, turn: Int, room: Rect?): Modifier =
    if (run == null || room == null) this else graphicsLayer { dance(run, turn, room) }

private fun GraphicsLayerScope.dance(run: SurpriseRun, turn: Int, room: Rect) {
    val share = minOf(a = run.seconds, b = SURPRISE_SECONDS - run.seconds, c = 1f).coerceAtLeast(0f)
    val step = sin((run.seconds * STEPS_PER_SECOND + turn * STEP_LATER) * PI.toFloat())
    // The layer begins in the corner of the scene.
    transformOrigin =
        TransformOrigin(pivotFractionX = room.center.x / size.width, pivotFractionY = room.bottom / size.height)
    rotationZ = share * step * SWAY_DEGREES
    translationY = -share * abs(step) * HOP * room.height
}

/** How long a surprise takes. */
internal const val SURPRISE_SECONDS = 7f
internal const val SURPRISE_MS = 7_000
private const val STILL_AT_SECONDS = 3.4f
private const val STILL_MS = 4_000L

// In front of the signs.
private const val FRONT = 2f

private const val STEPS_PER_SECOND = 2.4f
private const val STEP_LATER = .35f
private const val SWAY_DEGREES = 8f
private const val HOP = .07f
