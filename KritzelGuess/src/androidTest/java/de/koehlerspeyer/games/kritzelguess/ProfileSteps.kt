/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess

import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasAnyDescendant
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

/**
 * Names Player 1 as a player does, on the profile page that opens from Home, and returns to Home. Also works right
 * after a cold start and in short windows.
 */
internal fun ComposeTestRule.editProfile(name: String, symbol: PlayerSymbol? = null) {
    // Home keeps the button disabled while recognition loads, and a click on it then does nothing.
    waitUntil(timeoutMillis = PROFILE_READY_MS) {
        onAllNodes(hasTestTag("profile_button") and isEnabled())
            .fetchSemanticsNodes(atLeastOneRootRequired = false)
            .isNotEmpty()
    }
    onNodeWithTag("profile_button").performScrollTo().performClick()
    onNodeWithTag("profile_edit").performClick()
    onNodeWithTag("profile_name").performScrollTo().performTextReplacement(name)
    closeSoftKeyboard()
    symbol?.let { onNodeWithTag("symbol_${it.name.lowercase()}").performScrollTo().performClick() }
    tapDialogButton(hasTestTag("profile_save"))
    tapPageBack()
    waitForIdle()
}

/** Taps a dialog button: tall dialogs pin their buttons below the body, short ones scroll them with it. */
internal fun ComposeTestRule.tapDialogButton(matcher: SemanticsMatcher) {
    val isScrolled = onAllNodes(matcher and hasAnyAncestor(hasScrollAction())).fetchSemanticsNodes().isNotEmpty()
    val button = onNode(matcher)
    if (isScrolled) button.performScrollTo()
    button.performClick()
}

/**
 * Taps a page's Back button. A phone's page scrolls it away with the content; a wide page pins it above the columns.
 */
internal fun ComposeTestRule.tapPageBack() = tapDialogButton(hasTestTag("page_back"))

private const val PROFILE_READY_MS = 120_000L

/**
 * Brings a node on the open profile tab into view. In a short window the whole page scrolls as well as the tab, and a
 * scroll to a node moves only the innermost list around it, so the tab comes into view on the page first.
 */
internal fun ComposeTestRule.scrollToOnTab(tag: String): SemanticsNodeInteraction {
    onNodeWithTag("profile_content").performScrollTo()
    return onNodeWithTag(tag).performScrollTo()
}

/**
 * Opens a tab of the profile page. Very large text moves the tabs into a row that scrolls sideways, and in a tiny
 * window the whole page scrolls, so the tab may first need to come into view. A scroll to a node moves only the
 * innermost list around it, so a row that scrolls sideways within the scrolling page comes into view first.
 */
internal fun ComposeTestRule.openProfileTab(name: String) {
    val tag = "profile_tab_$name"
    val row = hasScrollAction() and hasAnyDescendant(hasTestTag(tag)) and hasAnyAncestor(hasScrollAction())
    if (onAllNodes(row).fetchSemanticsNodes().isNotEmpty()) onNode(row).performScrollTo()
    val isScrolling =
        onAllNodes(hasTestTag(tag) and hasAnyAncestor(hasScrollAction())).fetchSemanticsNodes().isNotEmpty()
    if (isScrolling) onNodeWithTag(tag).performScrollTo()
    onNodeWithTag(tag).performClick().assertIsSelected()
}
