/*
 * Copyright (c) 2026 Jens Köhler <jens+turbodoodle@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package com.turbodoodle.game.ui

import com.turbodoodle.game.game.GameState
import com.turbodoodle.game.game.GameViewModel

internal data class GamePresentation(
    val state: GameState,
    val viewModel: GameViewModel,
    val revision: Long,
    val isShowPrompt: Boolean,
    val isShowWrongGuess: Boolean,
)
