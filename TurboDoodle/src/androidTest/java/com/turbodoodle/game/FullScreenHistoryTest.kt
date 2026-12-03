/*
 * Copyright (c) 2026 Jens Köhler <jens+turbodoodle@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package com.turbodoodle.game

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.lifecycle.ViewModelProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.turbodoodle.game.game.GameViewModel
import java.util.Locale
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class FullScreenHistoryTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()

    @Test
    fun largeStatusAndTimestampedHistoryRemainAvailableInFullScreenAndResults() {
        val vm = ViewModelProvider(compose.activity)[GameViewModel::class.java]
        compose.waitUntil(10000) { !vm.state.value.loading }
        compose.runOnIdle { vm.setGameMode(com.turbodoodle.game.game.GameMode.DIFFICULT) }
        compose.waitUntil(10000) { !vm.state.value.loading }
        compose.onNodeWithTag("play").performScrollTo().performClick()
        compose.onNodeWithTag("player_count_1").performClick()
        compose.onNodeWithTag("confirm_players").performClick()
        compose.onNodeWithTag("start_round").performClick()
        compose.onNodeWithTag("fullscreen_time").assertIsDisplayed()
        compose.onNodeWithTag("fullscreen_points").assertIsDisplayed()
        compose.runOnIdle {
            assertTrue(vm.state.value.roundTimeLeftMs in 1L..60000L)
            assertTrue(vm.state.value.remainingScore in 1..vm.state.value.roundMaximumScore)
        }
        compose.onNodeWithTag("fullscreen_guess").assertIsDisplayed().assertTextEquals("No guess yet")
        compose.onNodeWithTag("drawing_canvas").performTouchInput { click(Offset(width * .2f, height * .7f)) }
        compose.waitUntil(10000) { vm.state.value.guessHistory.isNotEmpty() }
        val first = vm.state.value.guessHistory.single()
        assertTrue(first.elapsedMilliseconds >= 5000)
        compose.onNodeWithTag("fullscreen_guess").assertTextEquals(vm.catalog!!.displayName(first.label))
        compose.onNodeWithText("History").performClick()
        compose.waitUntil(5000) { compose.onAllNodesWithTag("guess_history_0").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag("guess_history_0").performScrollTo().assertIsDisplayed()
        compose
            .onNodeWithText(String.format(Locale.getDefault(), "%.1f s", first.elapsedMilliseconds / 1000.0))
            .assertIsDisplayed()
        compose.onNodeWithText("Close history").performClick()
        compose.onNodeWithTag("drawing_canvas").performTouchInput {
            swipe(Offset(width * .1f, height * .7f), Offset(width * .8f, height * .7f), 300)
        }
        compose.waitUntil(10000) { vm.state.value.guessHistory.size >= 2 }
        compose.onNodeWithText("Skip").performClick()
        compose.onNodeWithTag("result_history").performClick()
        compose.waitUntil(5000) { compose.onAllNodesWithTag("guess_history_1").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag("guess_history_1").performScrollTo().assertIsDisplayed()
        compose.runOnIdle {
            val history = vm.state.value.roundResults.single().guessHistory
            assertEquals(2, history.size)
            assertTrue(history[1].elapsedMilliseconds - history[0].elapsedMilliseconds >= 3000)
        }
        compose.onNodeWithText("Close history").performClick()
        compose.onNodeWithText("Next Round").performClick()
        compose.onNodeWithTag("fullscreen_time").assertIsDisplayed()
        compose.onNodeWithTag("fullscreen_guess").assertTextEquals("No guess yet")
        compose.runOnIdle {
            assertTrue(vm.state.value.roundTimeLeftMs in 1L..60000L)
            assertTrue(vm.state.value.guessHistory.isEmpty())
        }
    }

    @Test
    fun homeTimingControlsConfigureSubsequentDrawings() {
        val vm = ViewModelProvider(compose.activity)[GameViewModel::class.java]
        compose.waitUntil(10000) { !vm.state.value.loading }
        compose.runOnIdle { vm.setGameMode(com.turbodoodle.game.game.GameMode.DIFFICULT) }
        compose.waitUntil(10000) { !vm.state.value.loading }
        compose.onNodeWithText("Options").performScrollTo().performClick()
        compose.onNodeWithTag("first_guess_delay").performScrollTo().performSemanticsAction(
            SemanticsActions.SetProgress,
        ) {
            it(10f)
        }
        compose.onNodeWithTag("guess_interval").performScrollTo().performSemanticsAction(SemanticsActions.SetProgress) {
            it(4f)
        }
        compose.onNodeWithTag("round_duration").performScrollTo().performSemanticsAction(SemanticsActions.SetProgress) {
            it(90f)
        }
        compose.onNodeWithTag("play").performScrollTo().performClick()
        compose.onNodeWithTag("player_count_1").performClick()
        compose.onNodeWithTag("confirm_players").performClick()
        compose.onNodeWithTag("start_round").performClick()
        compose.runOnIdle {
            assertEquals(10000L, vm.state.value.firstGuessDelayMs)
            assertEquals(4000L, vm.state.value.guessIntervalMs)
            assertTrue(vm.state.value.roundTimeLeftMs in 1L..90000L)
        }
        compose.onNodeWithText("Skip").performClick()
        compose.onNodeWithText("Next Round").performClick()
        compose.runOnIdle {
            assertEquals(10000L, vm.state.value.nextGuessAtMs)
            assertTrue(vm.state.value.roundTimeLeftMs in 1L..90000L)
            assertEquals(com.turbodoodle.game.game.GamePhase.Drawing, vm.state.value.phase)
        }
    }
}
