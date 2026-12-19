/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.lifecycle.ViewModelProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.koehlerspeyer.games.kritzelguess.data.DoodleNames
import de.koehlerspeyer.games.kritzelguess.game.GamePhase
import de.koehlerspeyer.games.kritzelguess.game.GameViewModel
import de.koehlerspeyer.games.kritzelguess.game.GuessAttempt
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.RuleChain
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class FullScreenHistoryTest {
    private val compose = createAndroidComposeRule<MainActivity>()
    @get:Rule val rules: RuleChain = RuleChain.outerRule(DefaultPlaySettingsRule()).around(compose)

    private fun showGameWithUnlikePrompts(): GameViewModel {
        val activity = compose.activity
        val game = compose.runOnIdle {
            val stock = ViewModelProvider(activity)[GameViewModel::class.java]
            stock.home()
            // The game starts on Easy, which needs the cat. No part of the traced apple resembles the two Difficult
            // prompts, so recognition cannot end the round.
            val config = stock.config.copy(targetAllowlist = setOf("cat", "great_wall_of_china", "typewriter"))
            val factory = AppContainer(activity.applicationContext, config).viewModelFactory
            ViewModelProvider(activity, factory)["history", GameViewModel::class.java]
        }
        activity.useTestAgeChecker(game)
        return game
    }

    @Test
    fun fullScreenHistory() {
        val vm = showGameWithUnlikePrompts()
        compose.waitUntil(10_000) { !vm.state.value.isLoading }
        compose.onNodeWithTag("play").performScrollTo().performClick()
        compose.onNodeWithTag("mode_difficult").performScrollTo().performClick()
        compose.onNodeWithTag("player_count_1").performClick()
        compose.onNodeWithTag("confirm_players").performClick()
        compose.waitUntil(10_000) { vm.state.value.isRoundStartEnabled }
        compose.onNodeWithTag("start_round").performClick()
        compose.onNodeWithTag("fullscreen_time").assertIsDisplayed()
        compose.onNodeWithTag("fullscreen_points").assertIsDisplayed()
        compose.runOnIdle {
            assertTrue(vm.state.value.roundTimeLeftMs in 1L..30_000L)
            assertTrue(vm.state.value.remainingScore in 1..vm.state.value.roundMaximumScore)
        }
        compose
            .onNodeWithTag("fullscreen_guess")
            .assertIsDisplayed()
            .assertTextEquals(compose.activity.getString(R.string.no_guess_yet))
        compose.awaitDrawingPrompt()
        assertTrue(LocalReferenceTrace.draw(vm, "apple") {} > 0)
        compose.waitUntil(10_000) { vm.state.value.guessHistory.isNotEmpty() }
        val first = vm.state.value.guessHistory.first()
        assertTrue(first.elapsedMilliseconds >= 5000)
        val shown = compose.onNodeWithTag("fullscreen_guess").fetchSemanticsNode().config[SemanticsProperties.Text]
        val names = DoodleNames(compose.activity)
        assertTrue(vm.state.value.guessHistory.any { names.displayName(it.label) == shown.single().text })
        compose.onNodeWithText(compose.activity.getString(R.string.history_short)).performClick()
        compose.waitUntil(5000) { compose.onAllNodesWithTag("guess_history_0").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag("guess_history_0").performScrollTo().assertIsDisplayed()
        compose
            .onNodeWithText(compose.activity.getString(R.string.time_value, first.elapsedMilliseconds / 1000.0))
            .assertIsDisplayed()
        compose.onNodeWithText(compose.activity.getString(R.string.close_history)).performClick()
        val strokes = vm.document.snapshot().strokes.size
        compose.waitForIdle()
        val area = DrawingTraceArea.read(vm)
        compose.onNodeWithTag("drawing_canvas").performTouchInput { click(area.safe.center - area.canvas.topLeft) }
        compose.runOnIdle { assertEquals(strokes + 1, vm.document.snapshot().strokes.size) }
        compose.waitUntil(10_000) { vm.state.value.guessHistory.size >= 2 }
        compose.onNodeWithText(compose.activity.getString(R.string.skip)).performClick()
        compose.onNodeWithTag("result_history").performClick()
        compose.waitUntil(5000) { compose.onAllNodesWithTag("guess_history_1").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag("guess_history_1").performScrollTo().assertIsDisplayed()
        compose.runOnIdle {
            val result = vm.state.value.roundResults.single()
            assertRecordedHistory(result.guessHistory, first)
        }
        compose.onNodeWithText(compose.activity.getString(R.string.close_history)).performClick()
        compose.onNodeWithText(compose.activity.getString(R.string.next_round)).performClick()
        compose.onNodeWithTag("fullscreen_time").assertIsDisplayed()
        compose.onNodeWithTag("fullscreen_guess").assertTextEquals(compose.activity.getString(R.string.no_guess_yet))
        compose.runOnIdle {
            assertTrue(vm.state.value.roundTimeLeftMs in 1L..30_000L)
            assertTrue(vm.state.value.guessHistory.isEmpty())
        }
    }

    private fun assertRecordedHistory(history: List<GuessAttempt>, first: GuessAttempt) {
        assertTrue(history.size >= 2)
        assertEquals(first, history.first())
        assertEquals(history.size, history.distinctBy { it.label }.size)
        history.zipWithNext().forEach { (earlier, later) ->
            assertTrue(later.elapsedMilliseconds - earlier.elapsedMilliseconds >= 3000)
        }
    }

    @Test
    fun homeTimingAffectsRounds() {
        val vm = ViewModelProvider(compose.activity)[GameViewModel::class.java]
        compose.waitUntil(10_000) { !vm.state.value.isLoading }
        compose.onNodeWithText(compose.activity.getString(R.string.options)).performScrollTo().performClick()
        compose.onNodeWithTag("first_guess_delay").assertDoesNotExist()
        compose.onNodeWithTag("guess_interval").assertDoesNotExist()
        compose.onNodeWithTag("round_duration").performScrollTo().performSemanticsAction(SemanticsActions.SetProgress) {
            it(200f)
        }
        compose.onNodeWithTag("mode_difficult").assertDoesNotExist()
        // Phones show the options as a dialog; wide screens keep them beside the buttons.
        if (compose.onAllNodesWithTag("close_options").fetchSemanticsNodes().isNotEmpty()) {
            compose.onNodeWithTag("close_options").performClick()
        }
        compose.onNodeWithTag("play").performScrollTo().performClick()
        compose.onNodeWithTag("mode_difficult").performClick()
        compose.onNodeWithTag("player_count_1").performClick()
        compose.onNodeWithTag("confirm_players").performClick()
        compose.waitUntil(10_000) { vm.state.value.isRoundStartEnabled }
        compose.onNodeWithTag("start_round").performClick()
        compose.runOnIdle {
            assertEquals(1000, vm.state.value.roundMaximumScore)
            assertEquals(5000L, vm.state.value.firstGuessDelayMs)
            assertEquals(3000L, vm.state.value.guessIntervalMs)
            assertTrue(vm.state.value.roundTimeLeftMs in 1L..60_000L)
        }
        compose.onNodeWithText(compose.activity.getString(R.string.skip)).performClick()
        compose.onNodeWithText(compose.activity.getString(R.string.next_round)).performClick()
        compose.runOnIdle {
            assertEquals(5000L, vm.state.value.nextGuessAtMs)
            assertTrue(vm.state.value.roundTimeLeftMs in 1L..60_000L)
            assertEquals(GamePhase.Drawing, vm.state.value.phase)
        }
    }
}
