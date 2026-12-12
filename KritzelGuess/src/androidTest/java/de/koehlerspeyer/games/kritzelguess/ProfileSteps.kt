/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess

import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.isEnabled
import androidx.compose.ui.test.junit4.ComposeTestRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.test.espresso.Espresso.closeSoftKeyboard
import de.koehlerspeyer.games.kritzelguess.multiplayer.PlayerSymbol

/** Names Player 1 on Home as a player does, also right after a cold start and in short windows. */
internal fun ComposeTestRule.editProfile(name: String, symbol: PlayerSymbol? = null) {
    // Home keeps the button disabled while recognition loads, and a click on it then does nothing.
    waitUntil(timeoutMillis = PROFILE_READY_MS) {
        onAllNodes(hasTestTag("profile_button") and isEnabled())
            .fetchSemanticsNodes(atLeastOneRootRequired = false)
            .isNotEmpty()
    }
    onNodeWithTag("profile_button").performScrollTo().performClick()
    onNodeWithTag("profile_name").performScrollTo().performTextReplacement(name)
    closeSoftKeyboard()
    symbol?.let { onNodeWithTag("symbol_${it.name.lowercase()}").performScrollTo().performClick() }
    // Tall dialogs pin Save below the scrolling body; short ones scroll it with the symbols.
    val isScrolled =
        onAllNodes(hasTestTag("profile_save") and hasAnyAncestor(hasScrollAction())).fetchSemanticsNodes().isNotEmpty()
    val save = onNodeWithTag("profile_save")
    if (isScrolled) save.performScrollTo()
    save.performClick()
    waitForIdle()
}

private const val PROFILE_READY_MS = 120_000L
