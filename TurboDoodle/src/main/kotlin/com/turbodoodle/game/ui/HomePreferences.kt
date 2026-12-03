/*
 * Copyright (c) 2026 Jens Köhler <jens+turbodoodle@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package com.turbodoodle.game.ui

import com.turbodoodle.game.game.GameMode

internal data class HomeActions(
    val onPlay: () -> Unit,
    val onHelp: () -> Unit,
    val onAbout: () -> Unit,
    val onHighScores: () -> Unit,
)

internal data class HomePreferences(
    val onDuration: (Long) -> Unit,
    val onMode: (GameMode) -> Unit,
    val isMusicEnabled: Boolean,
    val onMusicEnabled: (Boolean) -> Unit,
    val autoAdvanceSeconds: Int,
    val onAutoAdvance: (Int) -> Unit,
)
