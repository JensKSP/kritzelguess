/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui.campaign

import android.animation.ValueAnimator
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import de.koehlerspeyer.games.kritzelguess.ui.theme.Ink

// In a small part of a split screen, the panels leave next to nothing of the paper. A long word without any width would
// take the text layout more memory than the device has. There the choice opens over the panels.
private val CardMinWidth = 200.dp
private val CardMinHeight = 240.dp

/**
 * On the card on blank paper, the player chooses what to draw, so nobody draws before they know what. Then a finger
 * shows how to draw until the first line.
 */
@Composable
internal fun StartHint(model: PaperModel, modifier: Modifier) {
    val attempt = model.attempt
    val isBlank = rememberPaperInk(model.document, attempt).isBlank
    // Whoever takes back the only line knows how it works.
    var hasDrawn by rememberSaveable(attempt.round.roundId) { mutableStateOf(false) }
    LaunchedEffect(isBlank) { if (!isBlank) hasDrawn = true }
    val isReady = isBlank && attempt.round.isDrawingEnabled && !attempt.isExampleShown
    BoxWithConstraints(modifier.testTag("journey_start_hint"), contentAlignment = Alignment.Center) {
        val hasRoom = maxWidth >= CardMinWidth && maxHeight >= CardMinHeight
        val isShown = isReady && hasRoom
        ChoiceCard(model, isShown = isShown && attempt.isChoosing)
        if (isReady && !hasRoom && attempt.isChoosing) ChoiceDialog(model)
        FingerHint(isShown = isShown && !attempt.isChoosing && !hasDrawn)
    }
}

@Composable
private fun FingerHint(isShown: Boolean) {
    AnimatedVisibility(
        visible = isShown,
        modifier = Modifier.testTag("journey_finger").clearAndSetSemantics {},
        enter = fadeIn(),
        exit = fadeOut(),
    ) {
        DrawingFinger(Modifier.size(width = 260.dp, height = 153.dp))
    }
}

@Composable
private fun DrawingFinger(modifier: Modifier) {
    val progress by fingerProgress()
    val wave = remember { PathParser().parsePathString(WAVE).toPath() }
    val measure = remember(wave) { PathMeasure().apply { setPath(wave, forceClosed = false) } }
    val hand = remember { PathParser().parsePathString(HAND).toPath() }
    Canvas(modifier) {
        val unit = size.width / HINT_UNITS
        scale(unit, pivot = Offset.Zero) {
            // The finger rests at the end of its line for a moment.
            val drawn = (progress / DRAWING_SHARE).coerceAtMost(1f) * measure.length
            val line = Path()
            measure.getSegment(startDistance = 0f, stopDistance = drawn, destination = line)
            drawPath(line, Ink.copy(alpha = LINE_ALPHA), style = HintLine)
            drawHand(hand, measure.getPosition(drawn))
        }
    }
}

// The tip of the finger touches [tip].
private fun DrawScope.drawHand(hand: Path, tip: Offset) =
    translate(left = tip.x, top = tip.y) {
        drawPath(hand, HandColor)
        drawPath(hand, Ink, style = HandLine)
    }

@Composable
private fun fingerProgress(): State<Float> {
    if (!ValueAnimator.areAnimatorsEnabled()) return remember { mutableFloatStateOf(1f) }
    return rememberInfiniteTransition(label = "finger")
        .animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(LOOP_MS, easing = LinearEasing)),
            label = "finger",
        )
}

private const val LOOP_MS = 2_600
private const val DRAWING_SHARE = .75f

// Both drawings use the same units. The hand starts at the tip of its finger.
private const val HINT_UNITS = 220f
private const val WAVE = "M12 78C36 8 74 8 92 52S146 96 164 34"
private const val HAND =
    "M-8 6C-8 -4 8 -4 8 6V32L28 36C37 38 40 44 39 52L35 74C34 81 29 85 22 85H-1C-7 85 -10 82 -13 78L-28 52" +
        "C-33 44 -24 37 -17 43L-8 51Z"
private const val LINE_ALPHA = .55f
private val HintLine = Stroke(width = 7f, cap = StrokeCap.Round, join = StrokeJoin.Round)
private val HandLine = Stroke(width = 3f, join = StrokeJoin.Round)
private val HandColor = Color(0xFFFBE3C0)
