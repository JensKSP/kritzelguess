/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui

internal data class GameNavigation(
    val onExit: () -> Unit,
    val onHighScores: () -> Unit,
)

internal data class ResultsNavigation(
    val onReplay: () -> Unit,
    val onHome: () -> Unit,
    val onHighScores: () -> Unit,
)

internal data class HistoryActions(
    val displayName: (String) -> String,
    val onHistory: (Int) -> Unit,
)

internal data class AppActions(
    val onQuickGame: (QuickGame) -> Unit,
    val onReplay: () -> Unit,
    val onHighScores: () -> Unit,
    val onExit: () -> Unit,
    val onTogether: () -> Unit = {},
    // Saves Player 1's edit and reports whether it was saved; a refused edit keeps the dialog open.
    val onProfileSave: (ProfileDraft) -> Boolean = { false },
    val homePages: HomePages = HomePages(),
)
