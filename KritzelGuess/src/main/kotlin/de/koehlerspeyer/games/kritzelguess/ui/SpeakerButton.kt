/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui

import android.animation.ValueAnimator
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import de.koehlerspeyer.games.kritzelguess.R
import de.koehlerspeyer.games.kritzelguess.ui.theme.Himmelblau
import de.koehlerspeyer.games.kritzelguess.ui.theme.Ink

internal const val SPEAKER_TILT_DEGREES = 4f
private const val WAVE_CYCLE_MS = 900
private const val WAVE_COUNT = 2
private const val WAVE_SWEEP_DEGREES = 100f
private const val WAVE_START_DEGREES = -WAVE_SWEEP_DEGREES / 2
private const val QUIET_WAVE_ALPHA = .25f

/**
 * A sky-blue sticker beside the prompt with a drawn loudspeaker; tapping it reads the word again. It is as big as the
 * back button, so a small child can hit it, and its waves move while the word is read.
 */
@Composable
internal fun SpeakerButton(
    isSpeaking: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    description: String = stringResource(R.string.read_aloud_button),
) {
    Surface(
        onClick = onClick,
        modifier =
            modifier
                .size(48.dp)
                .rotate(SPEAKER_TILT_DEGREES)
                .comicShadow(CircleShape, Ink, 3.dp)
                .semantics { contentDescription = description }
                .testTag("speak_prompt"),
        shape = CircleShape,
        color = Himmelblau,
        border = BorderStroke(2.dp, Ink),
    ) {
        SpeakerGlyph(isSpeaking = isSpeaking, color = Ink, modifier = Modifier.padding(11.dp))
    }
}

/**
 * A loudspeaker drawn in [color] with two sound waves, which pulse outwards while [isSpeaking]. A [isMuted] speaker is
 * struck through and has no waves.
 */
@Composable
internal fun SpeakerGlyph(isSpeaking: Boolean, color: Color, modifier: Modifier = Modifier, isMuted: Boolean = false) {
    // The waves only move while the word is read, and not with animations turned off in the system settings.
    val phase = if (isSpeaking && ValueAnimator.areAnimatorsEnabled()) rememberWavePhase() else null
    Canvas(modifier) {
        val line = size.minDimension * .12f
        val cone =
            Path().apply {
                moveTo(x = size.width * .06f, y = size.height * .36f)
                lineTo(x = size.width * .24f, y = size.height * .36f)
                lineTo(x = size.width * .46f, y = size.height * .14f)
                lineTo(x = size.width * .46f, y = size.height * .86f)
                lineTo(x = size.width * .24f, y = size.height * .64f)
                lineTo(x = size.width * .06f, y = size.height * .64f)
                close()
            }
        drawPath(cone, color)
        drawPath(cone, color, style = Stroke(width = line, join = StrokeJoin.Round))
        if (isMuted) {
            drawLine(
                color = color,
                start = Offset(x = size.width * .12f, y = size.height * .1f),
                end = Offset(x = size.width * .88f, y = size.height * .9f),
                strokeWidth = line,
                cap = StrokeCap.Round,
            )
        } else {
            repeat(WAVE_COUNT) { wave -> drawWave(wave = wave, color = color, line = line, phase = phase) }
        }
    }
}

@Composable
private fun rememberWavePhase(): State<Float> =
    rememberInfiniteTransition(label = "speaker waves")
        .animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(WAVE_CYCLE_MS, easing = LinearEasing)),
            label = "wave phase",
        )

// Each cycle starts quiet, then the inner wave lights up and then the outer one, like sound leaving the speaker.
private fun DrawScope.drawWave(wave: Int, color: Color, line: Float, phase: State<Float>?) {
    val radius = size.minDimension * (.2f + .18f * wave)
    val lit = (wave + 1f) / (WAVE_COUNT + 1)
    val alpha = if (phase == null || phase.value >= lit) 1f else QUIET_WAVE_ALPHA
    drawArc(
        color = color.copy(alpha = alpha),
        startAngle = WAVE_START_DEGREES,
        sweepAngle = WAVE_SWEEP_DEGREES,
        useCenter = false,
        topLeft = Offset(x = size.width * .5f - radius, y = size.height * .5f - radius),
        size = Size(width = radius * 2, height = radius * 2),
        style = Stroke(width = line, cap = StrokeCap.Round),
    )
}
