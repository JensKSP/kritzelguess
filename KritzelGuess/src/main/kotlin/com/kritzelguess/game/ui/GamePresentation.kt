/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package com.kritzelguess.game.ui

import com.kritzelguess.game.game.GameState
import com.kritzelguess.game.game.GameViewModel

internal data class GamePresentation(
    val state: GameState,
    val viewModel: GameViewModel,
    val revision: Long,
    val isShowPrompt: Boolean,
    val isShowWrongGuess: Boolean,
)
