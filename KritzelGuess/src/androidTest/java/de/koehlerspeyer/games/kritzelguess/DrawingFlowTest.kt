/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess

import androidx.compose.ui.test.assertContentDescriptionEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.lifecycle.ViewModelProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.koehlerspeyer.games.kritzelguess.game.GameViewModel
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class DrawingFlowTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()

    @Test
    fun realRoundsReplayAndSkip() {
        val vm = ViewModelProvider(compose.activity)[GameViewModel::class.java]
        compose.waitUntil(10_000) { !vm.state.value.isLoading }
        compose.onNodeWithText("Play").performScrollTo().performClick()
        compose.onNodeWithTag("player_count_1").performClick()
        compose.onNodeWithTag("confirm_players").performClick()
        compose.onNodeWithTag("target").assertContentDescriptionEquals("Hidden until Start")
        compose.onNodeWithTag("start_round").performClick()
        val difficulties = listOf(R.string.mode_easy, R.string.mode_medium, R.string.mode_difficult)
        val models = listOf(R.string.model_quick_draw_100, R.string.model_se_resnet, R.string.model_sketchformer)
        repeat(3) { round ->
            compose.waitUntil(10_000) { vm.state.value.isDrawingEnabled }
            compose
                .onNodeWithTag("round_difficulty")
                .assertIsDisplayed()
                .assertTextEquals(
                    compose.activity.getString(
                        R.string.round_difficulty,
                        compose.activity.getString(difficulties[round]),
                    ),
                )
            compose
                .onNodeWithTag("round_guessing_model")
                .assertIsDisplayed()
                .assertTextEquals(
                    compose.activity.getString(
                        R.string.round_guessing_model,
                        compose.activity.getString(models[round]),
                    ),
                )
            compose.onNodeWithText("Skip").performClick()
            compose.onNodeWithText(if (round == 2) "View Summary" else "Next Round").performClick()
        }
        compose.onNodeWithText("Play Again").performClick()
        compose.onNodeWithTag("player_count_1").performClick()
        compose.onNodeWithTag("confirm_players").performClick()
        compose.waitUntil(10_000) { vm.state.value.isRoundStartEnabled }
        compose.onNodeWithTag("start_round").performClick()
        compose.onNodeWithText("Skip").performClick()
        compose.onNodeWithText("Skipped").assertExists()
    }

    @Test
    fun drawingPromptFlashesAfterStart() {
        compose.waitUntil(10_000) { compose.onAllNodesWithText("Play").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText("Play").performScrollTo().performClick()
        compose.onNodeWithTag("player_count_1").performClick()
        compose.onNodeWithTag("confirm_players").performClick()
        compose.waitUntil(10_000) { compose.onAllNodesWithTag("start_round").fetchSemanticsNodes().isNotEmpty() }
        compose.mainClock.autoAdvance = false
        compose.onNodeWithTag("start_round").performClick()
        compose.mainClock.advanceTimeBy(300)
        compose.waitForIdle()
        compose.onNodeWithTag("prompt_flash").assertIsDisplayed()
    }
}
