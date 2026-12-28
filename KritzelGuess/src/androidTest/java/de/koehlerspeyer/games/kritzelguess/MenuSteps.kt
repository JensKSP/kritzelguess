/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess

import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.isEnabled
import androidx.compose.ui.test.junit4.ComposeTestRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import de.koehlerspeyer.games.kritzelguess.ui.QuickGame

/** Opens the setup of a [game] from Home, as a player does. Works on Home's first page and among the quick games. */
internal fun ComposeTestRule.openQuickGame(game: QuickGame) {
    openQuickGames()
    // The cards wait for the model.
    waitUntil(timeoutMillis = MENU_READY_MS) {
        onAllNodes(hasTestTag(game.tag) and isEnabled())
            .fetchSemanticsNodes(atLeastOneRootRequired = false)
            .isNotEmpty()
    }
    tapDialogButton(hasTestTag(game.tag))
}

/** Opens the page with the quick games, the rules and the high scores. */
internal fun ComposeTestRule.openQuickGames() {
    val isOnFirstPage = onAllNodes(hasTestTag("quick_game")).fetchSemanticsNodes().isNotEmpty()
    if (isOnFirstPage) tapDialogButton(hasTestTag("quick_game"))
}

/** Starts a [game] for Player 1 alone with the difficulty that is already chosen. */
internal fun ComposeTestRule.playAlone(game: QuickGame = QuickGame.POINTS) {
    openQuickGame(game)
    onNodeWithTag("confirm_difficulty").performClick()
}

/** Opens the options from Home's first page. [tapPageBack] closes them. */
internal fun ComposeTestRule.openOptions() {
    onNodeWithTag("options_button").performClick()
}

private const val MENU_READY_MS = 120_000L
