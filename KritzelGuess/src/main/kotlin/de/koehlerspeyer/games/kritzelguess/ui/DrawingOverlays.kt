/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import de.koehlerspeyer.games.kritzelguess.R
import de.koehlerspeyer.games.kritzelguess.game.GamePhase
import de.koehlerspeyer.games.kritzelguess.game.GameState
import de.koehlerspeyer.games.kritzelguess.ui.theme.Geranienrot
import de.koehlerspeyer.games.kritzelguess.ui.theme.Ink
import de.koehlerspeyer.games.kritzelguess.ui.theme.Lodengruen
import de.koehlerspeyer.games.kritzelguess.ui.theme.Paper
import de.koehlerspeyer.games.kritzelguess.ui.theme.Senf
import kotlinx.coroutines.delay

private const val WRONG_GUESS_FLASH_MS = 1800L
private const val BANNER_FADE_MS = 160
private const val BANNER_SLIDE_MS = 200
private const val BANNER_SLIDE_DIVISOR = 4
private const val PROMPT_TILT_DEGREES = -3f
private val BannerShape = RoundedCornerShape(16.dp)
private val PromptShape = RoundedCornerShape(28.dp)

private data class CardLook(val shape: Shape, val color: Color, val contentColor: Color, val line: Dp)

// A card over the paper that only shows something. A Surface would take the touches, and passing them on is not enough:
// Compose ends a line that was begun on a card as soon as the card goes away.
@Composable
private fun TouchlessCard(look: CardLook, modifier: Modifier, content: @Composable () -> Unit) {
    Box(
        modifier.border(BorderStroke(look.line, Ink), look.shape).background(look.color, look.shape).clip(look.shape),
        propagateMinConstraints = true,
    ) {
        CompositionLocalProvider(LocalContentColor provides look.contentColor, content = content)
    }
}

/** Whether the robot's latest wrong guess shows over the paper. It comes with [sound]. */
@Composable
internal fun rememberWrongGuessFlash(state: GameState, sound: () -> Unit = LocalWrongGuessSound.current): Boolean {
    // Guesses from before this screen opened are no news.
    var announcedAttempt by rememberSaveable(state.sessionId, state.roundId) { mutableIntStateOf(state.guessAttempts) }
    var isVisible by remember(key1 = state.sessionId, key2 = state.roundId) { mutableStateOf(false) }
    val wrongGuessSound by rememberUpdatedState(sound)
    LaunchedEffect(keys = arrayOf<Any>(state.sessionId, state.roundId, state.phase, state.guessAttempts)) {
        isVisible = false
        // The journey counts its attempts anew after Android has ended the app.
        announcedAttempt = announcedAttempt.coerceAtMost(state.guessAttempts)
        if (state.phase == GamePhase.Drawing && state.guessAttempts > announcedAttempt) {
            announcedAttempt = state.guessAttempts
            // A restored drawing waits paused for Resume; its earlier guesses are not announced again.
            if (state.guessHistory.isNotEmpty() && !state.isPaused) {
                wrongGuessSound()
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
        modifier = modifier,
        enter =
            fadeIn(tween(BANNER_FADE_MS)) +
                slideInVertically(tween(BANNER_SLIDE_MS)) { -it / BANNER_SLIDE_DIVISOR } +
                scaleIn(initialScale = .94f),
        exit =
            fadeOut(tween(BANNER_FADE_MS)) + slideOutVertically(tween(BANNER_FADE_MS)) { -it / BANNER_SLIDE_DIVISOR },
    ) {
        // A geranium-red speech sticker with only the wrong guess, quick to read while drawing. Its hard shadow stays
        // inside the banner's slot.
        TouchlessCard(
            look = CardLook(shape = BannerShape, color = Geranienrot, contentColor = Color.White, line = 2.dp),
            modifier = Modifier.fillMaxWidth().comicShadow(BannerShape, Ink, 4.dp).testTag("wrong_guess_overlay"),
        ) {
            Row(
                Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                GuesserAvatar(size = 44.dp)
                Column(Modifier.weight(1f)) {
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
    val voice = LocalPromptVoice.current
    AnimatedVisibility(
        visible = isVisible,
        modifier = modifier.padding(24.dp),
        enter = fadeIn() + scaleIn(initialScale = .82f),
        exit = fadeOut() + scaleOut(targetScale = 1.08f),
    ) {
        // The paper is light in both themes, so the flash is always a dark ink card, tilted like a
        // note slapped onto the page, with a mustard shadow instead of a soft elevation blur.
        TouchlessCard(
            look = CardLook(shape = PromptShape, color = Ink, contentColor = Paper, line = 3.dp),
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
                    // The card's own loudspeaker: its waves move while the word is read aloud.
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        if (voice.isAvailable) {
                            SpeakerGlyph(isSpeaking = voice.isSpeaking, color = Senf, modifier = Modifier.size(20.dp))
                        }
                        Text(
                            stringResource(R.string.draw_label),
                            style = MaterialTheme.typography.labelLarge,
                            color = Senf,
                        )
                    }
                    Text(
                        text = humanizePrompt(target),
                        style = MaterialTheme.typography.displayLarge.syllableBreaks(),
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

@Composable private fun humanizePrompt(label: String): String = doodleName(label)

/**
 * A loden-green "Sauber!" rubber stamp pressed onto a recognized drawing, the way a teacher stamps a good page. It is
 * decoration: the result card below says the same in words for screen readers.
 */
@Composable
internal fun SauberStamp(isVisible: Boolean, modifier: Modifier = Modifier) {
    AnimatedVisibility(
        visible = isVisible,
        modifier = modifier,
        enter = scaleIn(tween(durationMillis = 220), initialScale = 1.6f) + fadeIn(),
        exit = fadeOut(),
    ) {
        Text(
            text = stringResource(R.string.recognized_stamp),
            modifier =
                Modifier.rotate(STAMP_TILT_DEGREES)
                    .background(Paper.copy(alpha = STAMP_PAPER_ALPHA), StampShape)
                    .border(BorderStroke(3.dp, Lodengruen), StampShape)
                    .padding(horizontal = 16.dp, vertical = 6.dp)
                    .clearAndSetSemantics {},
            color = Lodengruen,
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Black,
        )
    }
}

private const val STAMP_TILT_DEGREES = -12f
private const val STAMP_PAPER_ALPHA = .85f
private val StampShape = RoundedCornerShape(12.dp)
