/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui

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
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import de.koehlerspeyer.games.kritzelguess.R
import de.koehlerspeyer.games.kritzelguess.game.GamePhase
import de.koehlerspeyer.games.kritzelguess.game.GameState
import de.koehlerspeyer.games.kritzelguess.ui.theme.Ink
import de.koehlerspeyer.games.kritzelguess.ui.theme.Paper
import de.koehlerspeyer.games.kritzelguess.ui.theme.Senf
import kotlinx.coroutines.delay

private const val WRONG_GUESS_BEEP_MS = 140
private const val WRONG_GUESS_FLASH_MS = 1800L
private const val BANNER_FADE_MS = 160
private const val BANNER_SLIDE_MS = 200
private const val BANNER_SLIDE_DIVISOR = 4
private const val PROMPT_TILT_DEGREES = -3f
private val BannerShape = RoundedCornerShape(16.dp)
private val PromptShape = RoundedCornerShape(28.dp)

@Composable
internal fun rememberWrongGuessFlash(state: GameState): Boolean {
    var announcedAttempt by rememberSaveable(state.sessionId, state.roundId) { mutableIntStateOf(0) }
    var isVisible by remember(key1 = state.sessionId, key2 = state.roundId) { mutableStateOf(false) }
    val tone = remember { ToneGenerator(AudioManager.STREAM_MUSIC, 80) }
    DisposableEffect(tone) { onDispose { tone.release() } }
    LaunchedEffect(state.sessionId, state.roundId, state.phase, state.guessAttempts) {
        isVisible = false
        if (state.phase == GamePhase.Drawing && state.guessAttempts > announcedAttempt) {
            announcedAttempt = state.guessAttempts
            if (state.guessHistory.isNotEmpty()) {
                tone.startTone(ToneGenerator.TONE_PROP_BEEP, WRONG_GUESS_BEEP_MS)
                isVisible = true
                delay(WRONG_GUESS_FLASH_MS)
                isVisible = false
            }
        }
    }
    return isVisible && state.isDrawingEnabled
}

@Composable
internal fun WrongGuessFlash(isVisible: Boolean, label: String, modifier: Modifier = Modifier) {
    AnimatedVisibility(
        visible = isVisible,
        modifier = modifier.passThroughPointerInput(),
        enter =
            fadeIn(tween(BANNER_FADE_MS)) +
                slideInVertically(tween(BANNER_SLIDE_MS)) { -it / BANNER_SLIDE_DIVISOR } +
                scaleIn(initialScale = .94f),
        exit =
            fadeOut(tween(BANNER_FADE_MS)) + slideOutVertically(tween(BANNER_FADE_MS)) { -it / BANNER_SLIDE_DIVISOR },
    ) {
        // A mustard speech sticker; its hard shadow stays inside the banner's slot on the canvas.
        Surface(
            modifier = Modifier.fillMaxWidth().comicShadow(BannerShape, Ink, 4.dp).testTag("wrong_guess_overlay"),
            shape = BannerShape,
            color = Senf,
            contentColor = Ink,
            border = BorderStroke(2.dp, Ink),
        ) {
            Row(
                Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(stringResource(R.string.model_guessed), style = MaterialTheme.typography.labelMedium)
                    Text(
                        text = label,
                        modifier = Modifier.testTag("wrong_guess_label"),
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
internal fun PromptFlash(isVisible: Boolean, target: String, modifier: Modifier = Modifier) {
    AnimatedVisibility(
        visible = isVisible,
        modifier = modifier.padding(24.dp).passThroughPointerInput(),
        enter = fadeIn() + scaleIn(initialScale = .82f),
        exit = fadeOut() + scaleOut(targetScale = 1.08f),
    ) {
        // The paper is light in both themes, so the flash is always a dark ink card, tilted like a
        // note slapped onto the page, with a mustard shadow instead of a soft elevation blur.
        Surface(
            shape = PromptShape,
            color = Ink,
            border = BorderStroke(3.dp, Ink),
            modifier =
                Modifier.widthIn(max = 560.dp)
                    .rotate(PROMPT_TILT_DEGREES)
                    .comicShadow(PromptShape, Senf, 8.dp)
                    .testTag("prompt_flash"),
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                RautenBand()
                Column(
                    Modifier.padding(horizontal = 40.dp, vertical = 24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        stringResource(R.string.draw_label),
                        style = MaterialTheme.typography.labelLarge,
                        color = Senf,
                    )
                    Text(
                        text = humanizePrompt(target),
                        style = MaterialTheme.typography.displayLarge,
                        color = Paper,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

private fun humanizePrompt(label: String): String =
    label.replace(oldChar = '_', newChar = ' ').replaceFirstChar { it.titlecase() }
