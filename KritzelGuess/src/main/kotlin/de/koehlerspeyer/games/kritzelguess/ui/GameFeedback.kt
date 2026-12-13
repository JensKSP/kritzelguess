/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import de.koehlerspeyer.games.kritzelguess.game.GamePhase
import de.koehlerspeyer.games.kritzelguess.game.GameState
import de.koehlerspeyer.games.kritzelguess.game.RoundOutcome
import kotlinx.coroutines.delay

private const val PROMPT_FLASH_MS = 1400L

/**
 * Shows the round's prompt card once as the drawing starts, and has [LocalPromptVoice] read the word with it. The card
 * and the voice do not come back when Android recreates the screen. The voice stops when the drawing ends or pauses.
 */
@Composable
internal fun rememberPromptFlash(state: GameState): Boolean {
    var feedbackCount by rememberSaveable(state.sessionId) { mutableIntStateOf(0) }
    var isPromptShown by rememberSaveable(state.sessionId, state.roundId) { mutableStateOf(false) }
    var isShowPrompt by remember(key1 = state.sessionId, key2 = state.roundId) { mutableStateOf(false) }
    val haptics = LocalHapticFeedback.current
    val voice = LocalPromptVoice.current
    val word = doodleName(state.target)
    // Each step away from drawing stops the word, also from a round's result to the game's summary.
    LaunchedEffect(keys = arrayOf<Any>(voice, state.sessionId, state.roundId, state.phase, state.isPaused)) {
        if (state.phase != GamePhase.Drawing || state.isPaused) voice.stop()
    }
    DisposableEffect(voice) { onDispose { voice.stop() } }
    LaunchedEffect(state.roundResults.size) {
        if (
            state.roundResults.size > feedbackCount &&
                state.roundResults.lastOrNull()?.outcome == RoundOutcome.RECOGNIZED
        ) {
            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
        }
        feedbackCount = state.roundResults.size
    }
    LaunchedEffect(state.roundId, state.phase) {
        if (state.phase == GamePhase.Drawing && !isPromptShown) {
            isPromptShown = true
            isShowPrompt = true
            // A drawing restored paused shows its card but waits silently; the speaker reads the word on request.
            if (!state.isPaused) voice.announce(word)
            delay(PROMPT_FLASH_MS)
            isShowPrompt = false
        }
    }
    return isShowPrompt
}
