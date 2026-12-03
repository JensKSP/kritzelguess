/*
 * Copyright (c) 2026 Jens Köhler <jens+turbodoodle@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package com.turbodoodle.game

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class DrawingFlowTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()

    @Test
    fun startThreeRealModelRoundsReplayAndSkip() {
        compose.waitUntil(10000) { compose.onAllNodesWithText("Play").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText("Play").performScrollTo().performClick()
        compose.onNodeWithTag("player_count_1").performClick()
        compose.onNodeWithTag("confirm_players").performClick()
        compose.onNodeWithTag("target").assertTextEquals("Hidden until Start")
        compose.onNodeWithTag("start_round").performClick()
        repeat(3) { round ->
            compose.onNodeWithText("Skip").performClick()
            compose.onNodeWithText(if (round == 2) "View Summary" else "Next Round").performClick()
        }
        compose.onNodeWithText("Play Again").performClick()
        compose.onNodeWithTag("player_count_1").performClick()
        compose.onNodeWithTag("confirm_players").performClick()
        compose.onNodeWithTag("start_round").performClick()
        compose.onNodeWithText("Skip").performClick()
        compose.onNodeWithText("Skipped").assertExists()
    }

    @Test
    fun drawingPromptFlashesAfterStart() {
        compose.waitUntil(10000) { compose.onAllNodesWithText("Play").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText("Play").performScrollTo().performClick()
        compose.onNodeWithTag("player_count_1").performClick()
        compose.onNodeWithTag("confirm_players").performClick()
        compose.waitUntil(10000) { compose.onAllNodesWithTag("start_round").fetchSemanticsNodes().isNotEmpty() }
        compose.mainClock.autoAdvance = false
        compose.onNodeWithTag("start_round").performClick()
        compose.mainClock.advanceTimeBy(300)
        compose.waitForIdle()
        compose.onNodeWithTag("prompt_flash").assertIsDisplayed()
    }
}
