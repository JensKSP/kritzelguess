/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui

import de.koehlerspeyer.games.kritzelguess.game.GameState
import de.koehlerspeyer.games.kritzelguess.game.GameViewModel

internal data class GamePresentation(
    val state: GameState,
    val viewModel: GameViewModel,
    val revision: Long,
    val isShowPrompt: Boolean,
    val isShowWrongGuess: Boolean,
    val isShowCheer: Boolean,
)
