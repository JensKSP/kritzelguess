/*
 * Copyright (c) 2026 Jens Köhler <jens+turbodoodle@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package com.turbodoodle.game.ui

import android.media.AudioManager
import android.media.ToneGenerator
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.turbodoodle.game.R
import com.turbodoodle.game.game.*
import com.turbodoodle.game.ui.theme.AccentLime
import com.turbodoodle.game.ui.theme.InkNavy
import kotlinx.coroutines.delay

@Composable
internal fun rememberWrongGuessFlash(state: GameState): Boolean {
    var announcedAttempt by rememberSaveable(state.sessionId, state.roundId) { mutableIntStateOf(0) }
    var visible by remember(state.sessionId, state.roundId) { mutableStateOf(false) }
    val tone = remember { ToneGenerator(AudioManager.STREAM_MUSIC, 80) }
    DisposableEffect(tone) { onDispose { tone.release() } }
    LaunchedEffect(state.sessionId, state.roundId, state.phase, state.guessAttempts) {
        visible = false
        if (state.phase == GamePhase.Drawing && state.guessAttempts > announcedAttempt) {
            announcedAttempt = state.guessAttempts
            if (state.guessHistory.isNotEmpty()) {
                tone.startTone(ToneGenerator.TONE_PROP_BEEP, 140)
                visible = true
                delay(1800)
                visible = false
            }
        }
    }
    return visible && state.drawingEnabled
}

@Composable
internal fun WrongGuessFlash(visible: Boolean, label: String, penalty: Int, modifier: Modifier = Modifier) {
    AnimatedVisibility(
        visible = visible,
        modifier = modifier.passThroughPointerInput(),
        enter = fadeIn(tween(160)) + slideInVertically(tween(200)) { -it / 4 } + scaleIn(initialScale = .94f),
        exit = fadeOut(tween(160)) + slideOutVertically(tween(160)) { -it / 4 },
    ) {
        Surface(
            modifier = Modifier.fillMaxWidth().testTag("wrong_guess_overlay"),
            shape = RoundedCornerShape(18.dp),
            color = AccentLime,
            contentColor = InkNavy,
            border = BorderStroke(2.dp, InkNavy),
            shadowElevation = 4.dp,
        ) {
            Row(
                Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(stringResource(R.string.model_guessed), style = MaterialTheme.typography.labelMedium)
                    Text(
                        label,
                        modifier = Modifier.testTag("wrong_guess_label"),
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Surface(color = InkNavy, contentColor = Color.White, shape = RoundedCornerShape(10.dp)) {
                    Text(
                        stringResource(R.string.wrong_guess_points, penalty),
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp).testTag("wrong_guess_points"),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

@Composable
internal fun PromptFlash(visible: Boolean, target: String, modifier: Modifier = Modifier) {
    AnimatedVisibility(
        visible = visible,
        modifier = modifier.padding(24.dp).passThroughPointerInput(),
        enter = fadeIn() + scaleIn(initialScale = .82f),
        exit = fadeOut() + scaleOut(targetScale = 1.08f),
    ) {
        // The canvas is white in both themes, so the flash is always dark ink. It is opaque
        // because a translucent surface lets its own shadow show through as a grey box.
        Surface(
            shape = RoundedCornerShape(32.dp),
            color = InkNavy,
            shadowElevation = 12.dp,
            modifier = Modifier.widthIn(max = 560.dp).testTag("prompt_flash"),
        ) {
            Column(
                Modifier.padding(horizontal = 40.dp, vertical = 28.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    stringResource(R.string.draw_label),
                    style = MaterialTheme.typography.labelLarge,
                    color = AccentLime,
                )
                Text(
                    humanizePrompt(target),
                    style = MaterialTheme.typography.displayLarge,
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

private fun humanizePrompt(label: String): String = label.replace('_', ' ').replaceFirstChar { it.titlecase() }
