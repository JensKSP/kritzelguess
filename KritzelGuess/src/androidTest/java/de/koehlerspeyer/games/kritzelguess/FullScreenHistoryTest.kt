/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess

import androidx.compose.ui.semantics.SemanticsActions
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
import de.koehlerspeyer.games.kritzelguess.game.MonotonicClock
import de.koehlerspeyer.games.kritzelguess.game.RoundOutcome
import de.koehlerspeyer.games.kritzelguess.ml.ClassifierFactory
import java.util.concurrent.atomic.AtomicLong
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.RuleChain
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class FullScreenHistoryTest {
    private val compose = createAndroidComposeRule<MainActivity>()
    @get:Rule val rules: RuleChain = RuleChain.outerRule(DefaultPlaySettingsRule()).around(compose)

    private fun showGameWithUnlikePrompts(clock: MonotonicClock): GameViewModel {
        val activity = compose.activity
        val game = compose.runOnIdle {
            val stock = ViewModelProvider(activity)[GameViewModel::class.java]
            stock.home()
            // The game starts on Easy, which needs the cat. No part of the traced apple resembles the two Difficult
            // prompts, so recognition cannot end the round.
            val config = stock.config.copy(targetAllowlist = setOf("cat", "great_wall_of_china", "typewriter"))
            GameViewModel(config, clock, ClassifierFactory(activity.assets)::create).also {
                activity.viewModelStore.put("history", it)
            }
        }
        activity.useTestAgeChecker(game)
        return game
    }

    @Test
    fun fullScreenHistory() {
        // On slow emulators, waiting for Compose to settle can consume the whole round before history opens.
        val now = AtomicLong(0)
        val vm = showGameWithUnlikePrompts(MonotonicClock(now::get))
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
            assertEquals(30_000L, vm.state.value.roundTimeLeftMs)
            assertEquals(vm.state.value.roundMaximumScore, vm.state.value.remainingScore)
        }
        compose
            .onNodeWithTag("fullscreen_guess")
            .assertIsDisplayed()
            .assertTextEquals(compose.activity.getString(R.string.no_guess_yet))
        compose.awaitDrawingPrompt()
        assertTrue(LocalReferenceTrace.draw(vm, "apple") {} > 0)
        now.set(5000)
        compose.waitUntil(10_000) { vm.state.value.guessHistory.isNotEmpty() }
        val first = verifyLiveHistory(vm, now)
        val strokes = compose.runOnIdle {
            assertTrue(vm.state.value.isDrawingEnabled)
            vm.document.snapshot().strokes.size
        }
        val area = DrawingTraceArea.read(vm)
        compose.onNodeWithTag("drawing_canvas").performTouchInput { click(area.safe.center - area.canvas.topLeft) }
        compose.runOnIdle { assertEquals(strokes + 1, vm.document.snapshot().strokes.size) }
        now.set(8000)
        compose.waitUntil(10_000) { vm.state.value.guessHistory.size >= 2 }
        compose.onNodeWithText(compose.activity.getString(R.string.skip)).performClick()
        compose.onNodeWithTag("result_history").performClick()
        compose.waitUntil(5000) { compose.onAllNodesWithTag("guess_history_1").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag("guess_history_1").performScrollTo().assertIsDisplayed()
        compose.runOnIdle {
            val result = vm.state.value.roundResults.single()
            assertEquals(RoundOutcome.SKIPPED, result.outcome)
            assertEquals(listOf(5000L, 8000L), result.guessHistory.map { it.elapsedMilliseconds })
            assertEquals(first, result.guessHistory.first())
            assertNotEquals(first.label, result.guessHistory.last().label)
        }
        compose.onNodeWithText(compose.activity.getString(R.string.close_history)).performClick()
        compose.onNodeWithText(compose.activity.getString(R.string.next_round)).performClick()
        compose.onNodeWithTag("fullscreen_time").assertIsDisplayed()
        compose.onNodeWithTag("fullscreen_guess").assertTextEquals(compose.activity.getString(R.string.no_guess_yet))
        compose.runOnIdle {
            assertEquals(30_000L, vm.state.value.roundTimeLeftMs)
            assertTrue(vm.state.value.guessHistory.isEmpty())
        }
    }

    private fun verifyLiveHistory(vm: GameViewModel, now: AtomicLong): GuessAttempt {
        val first = vm.state.value.guessHistory.single()
        assertEquals(5000L, first.elapsedMilliseconds)
        compose
            .onNodeWithTag("fullscreen_guess")
            .assertTextEquals(DoodleNames(compose.activity).displayName(first.label))
        compose.onNodeWithText(compose.activity.getString(R.string.history_short)).performClick()
        compose.waitUntil(5000) { compose.onAllNodesWithTag("guess_history_0").fetchSemanticsNodes().isNotEmpty() }
        // History leaves the countdown running while the player reads the first guess.
        now.set(6000)
        compose.waitUntil(5000) { vm.state.value.roundTimeLeftMs == 24_000L }
        compose.onNodeWithTag("guess_history_0").performScrollTo().assertIsDisplayed()
        compose
            .onNodeWithText(compose.activity.getString(R.string.time_value, first.elapsedMilliseconds / 1000.0))
            .assertIsDisplayed()
        compose.onNodeWithText(compose.activity.getString(R.string.close_history)).performClick()
        return first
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
