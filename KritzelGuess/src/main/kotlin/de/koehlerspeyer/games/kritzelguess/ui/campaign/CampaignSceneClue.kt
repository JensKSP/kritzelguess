/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui.campaign

import android.animation.ValueAnimator
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.roundToIntRect
import androidx.compose.ui.unit.toSize
import de.koehlerspeyer.games.kritzelguess.R
import de.koehlerspeyer.games.kritzelguess.ui.theme.RautenWeiss
import kotlin.math.abs

/**
 * What looks odd in the scenery. It opens the paper for the hidden drawing, but no word or sign tells the player so.
 */
@Composable
internal fun SceneClue(layout: SceneLayout, isFound: Boolean, onFind: ((String) -> Unit)?) {
    val secret = layout.arrangement.secret ?: return
    val item = if (isFound) secret.found else secret.clue
    // In the small picture on Home nothing moves.
    val bob = if (secret.isBobbing && !isFound && onFind != null) rememberBob() else null
    if (item != null) {
        Canvas(Modifier.fillMaxSize()) {
            if (bob == null) drawItem(item, layout) else drawBobbing(item, layout, bob.value)
        }
    }
    if (!isFound && onFind != null) {
        ClueButton(checkNotNull(layout.room(secret.placeId)), secret.placeId) { onFind(secret.placeId) }
    }
}

// Screen readers hear that something is odd here, as everybody else can see it.
@Composable
private fun ClueButton(room: Rect, placeId: String, onFind: () -> Unit) {
    val description = stringResource(R.string.campaign_scene_clue)
    val density = LocalDensity.current
    val area = room.atLeast(with(density) { SmallestButton.toPx() }).roundToIntRect()
    Spacer(
        Modifier.absoluteOffset { area.topLeft }
            .size(with(density) { area.size.toSize().toDpSize() })
            .testTag("journey_place_$placeId")
            .semantics { contentDescription = description }
            // A mark under the finger would only show how large the button is.
            .clickable(interactionSource = null, indication = null, role = Role.Button, onClick = onFind),
    )
}

/** This room or, around the same middle, one that is [size] pixels wide and high. */
internal fun Rect.atLeast(size: Float): Rect {
    val room = Size(width = maxOf(a = width, b = size), height = maxOf(a = height, b = size))
    return Rect(offset = center - Offset(x = room.width / 2, y = room.height / 2), size = room)
}

// From 1 down to 0, twice every few seconds. Without animations it stays up, so the rings in the water show.
@Composable
private fun rememberBob(): State<Float> {
    if (!ValueAnimator.areAnimatorsEnabled()) return remember { mutableFloatStateOf(HALF_WAY) }
    return rememberInfiniteTransition(label = "bobbing")
        .animateFloat(
            initialValue = 0f,
            targetValue = 0f,
            animationSpec =
                infiniteRepeatable(
                    keyframes {
                        durationMillis = BOB_EVERY_MS
                        Bobs.forEachIndexed { step, height -> height at BOB_START_MS + step * BOB_STEP_MS }
                    },
                ),
            label = "bobbing",
        )
}

private fun DrawScope.drawBobbing(item: SceneItem, layout: SceneLayout, height: Float) {
    val foot = layout.point(x = item.x, y = item.ground)
    val rise = abs(height)
    if (rise > 0f) {
        repeat(RINGS) { ring ->
            val radius = (RING + ring * RING_STEP) * (1 + rise) * layout.unit
            drawOval(
                color = RautenWeiss.copy(alpha = rise * RING_ALPHA),
                topLeft = foot - Offset(x = radius, y = radius * RING_TILT),
                size = Size(width = 2 * radius, height = 2 * radius * RING_TILT),
                style = Stroke(RING_PEN * layout.unit),
            )
        }
    }
    translate(top = -height * BOB_HEIGHT * layout.unit) {
        rotate(degrees = height * BOB_DEGREES, pivot = foot) { drawItem(item, layout) }
    }
}

// Up, down, up again and back to rest.
private val Bobs = listOf(0f, 1f, -.5f, .5f, 0f)

/** What a finger needs. */
internal val SmallestButton = 48.dp

private const val HALF_WAY = .5f
private const val BOB_EVERY_MS = 6_000
private const val BOB_START_MS = 3_200
private const val BOB_STEP_MS = 320
private const val BOB_HEIGHT = 5f
private const val BOB_DEGREES = 14f
private const val RINGS = 2
private const val RING = 11f
private const val RING_STEP = 6f
private const val RING_PEN = 1.4f
private const val RING_TILT = .32f
private const val RING_ALPHA = .9f
