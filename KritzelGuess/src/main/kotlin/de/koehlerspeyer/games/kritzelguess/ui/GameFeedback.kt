/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui

import androidx.compose.runtime.Composable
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

@Composable
internal fun rememberPromptFlash(state: GameState): Boolean {
    var feedbackCount by rememberSaveable(state.sessionId) { mutableIntStateOf(0) }
    var isPromptShown by rememberSaveable(state.sessionId, state.roundId) { mutableStateOf(false) }
    var isShowPrompt by remember(key1 = state.sessionId, key2 = state.roundId) { mutableStateOf(false) }
    val haptics = LocalHapticFeedback.current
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
            delay(PROMPT_FLASH_MS)
            isShowPrompt = false
        }
    }
    return isShowPrompt
}
