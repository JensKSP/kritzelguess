/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess

import androidx.compose.ui.test.junit4.ComposeTestRule
import androidx.compose.ui.test.onAllNodesWithTag
import de.koehlerspeyer.games.kritzelguess.game.multiplayer.MultiplayerViewModel

private const val UI_WAIT_MS = 30_000L

/**
 * Wait until this device takes ink and nothing covers its paper. Nearby can change its radio during a match, which
 * pauses it for a moment. After a late pause message the popup stays until this device resumes, later than the host.
 */
internal fun ComposeTestRule.awaitOpenPaper(controller: MultiplayerViewModel) {
    waitUntil(UI_WAIT_MS) {
        val isRunning = controller.state.value.match?.isPaused == false
        val isResumed = controller.game.networkResumeAtMs.value == null && controller.game.state.value.isDrawingEnabled
        isRunning && isResumed && !hasTag("prompt_flash")
    }
    waitForIdle()
}

/** Wait until the final results replaced the last round, whose reveal looks much the same. */
internal fun ComposeTestRule.awaitFinalResultsUi(isHost: Boolean) {
    waitUntil(UI_WAIT_MS) {
        hasTag("multiplayer_reveal") && !hasTag("multiplayer_next") && (!isHost || hasTag("multiplayer_return_lobby"))
    }
}

private fun ComposeTestRule.hasTag(tag: String) = onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty()
