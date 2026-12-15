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
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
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

// Shorter than the fastest automatic next round, so the whole drawing shows before it goes.
internal const val CHEER_MS = 2200L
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
    val wrongGuessSound = LocalWrongGuessSound.current
    LaunchedEffect(keys = arrayOf<Any>(state.sessionId, state.roundId, state.phase, state.guessAttempts)) {
        isVisible = false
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

/** A geranium-red sticker: the robot's latest wrong guess, announced with a remark. */
@Composable
internal fun WrongGuessFlash(isVisible: Boolean, remark: String, label: String, modifier: Modifier = Modifier) {
    RobotBanner(isVisible = isVisible, color = Geranienrot, tag = "wrong_guess_overlay", modifier = modifier) {
        Text(
            text = remark,
            modifier = Modifier.testTag("wrong_guess_remark"),
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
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

/**
 * Whether the robot still cheers a recognized drawing. It stops after [CHEER_MS], so the drawing is all to see. Call it
 * above the portrait and landscape layouts, or a turned device cheers again.
 */
@Composable
internal fun rememberCheer(state: GameState): Boolean {
    val isRecognized = state.phase == GamePhase.Recognized
    var isOver by rememberSaveable(state.sessionId, state.roundId) { mutableStateOf(false) }
    LaunchedEffect(keys = arrayOf<Any>(state.sessionId, state.roundId, isRecognized)) {
        if (isRecognized) {
            delay(CHEER_MS)
            isOver = true
        }
    }
    return isRecognized && !isOver
}

/** A loden-green sticker with the robot's remark on a recognized drawing. */
@Composable
internal fun RecognizedFlash(isVisible: Boolean, state: GameState, modifier: Modifier = Modifier) {
    val result = state.roundResults.lastOrNull() ?: return
    RobotBanner(isVisible = isVisible, color = Lodengruen, tag = "recognized_overlay", modifier = modifier) {
        Text(
            text = resultLine(state, result),
            modifier = Modifier.testTag("robot_remark"),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
        )
    }
}

// The robot's speech sticker at the top of the canvas. Strokes pass through it.
@Composable
private fun RobotBanner(
    isVisible: Boolean,
    color: Color,
    tag: String,
    modifier: Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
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
        // The hard shadow stays inside the banner's slot.
        Surface(
            modifier = Modifier.fillMaxWidth().comicShadow(BannerShape, Ink, 4.dp).testTag(tag),
            shape = BannerShape,
            color = color,
            contentColor = Color.White,
            border = BorderStroke(2.dp, Ink),
        ) {
            Row(
                Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                GuesserAvatar(size = 44.dp)
                Column(Modifier.weight(1f), content = content)
            }
        }
    }
}

@Composable
internal fun PromptFlash(isVisible: Boolean, target: String, modifier: Modifier = Modifier) {
    val voice = LocalPromptVoice.current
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
