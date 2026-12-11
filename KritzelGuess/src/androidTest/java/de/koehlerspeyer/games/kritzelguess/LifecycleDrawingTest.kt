/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess

import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModelProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.koehlerspeyer.games.kritzelguess.game.GameViewModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class LifecycleDrawingTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()

    private fun viewModel() = ViewModelProvider(compose.activity)[GameViewModel::class.java]

    private fun play() {
        compose.waitUntil(10_000) { !viewModel().state.value.isLoading }
        compose.onNodeWithTag("play").performScrollTo().performClick()
        compose.onNodeWithTag("player_count_1").performClick()
        compose.onNodeWithTag("confirm_players").performClick()
        compose.waitUntil(10_000) { viewModel().state.value.isRoundStartEnabled }
        compose.onNodeWithTag("start_round").performClick()
        compose.onNodeWithTag("drawing_canvas").assertExists()
    }

    @Test
    fun helpUndoAndResultLock() {
        val activity = compose.activity
        compose.onNodeWithTag("about").performScrollTo().performClick()
        compose.onNodeWithTag("app_author").assertTextEquals(activity.getString(R.string.author))
        compose
            .onNodeWithTag("app_version")
            .assertTextEquals(activity.getString(R.string.version, BuildConfig.VERSION_NAME, BuildConfig.VERSION_CODE))
        compose.onNodeWithTag("build_source").assertExists()
        compose.onNodeWithText(activity.getString(R.string.oss_title)).assertExists()
        // Back is the first item on the About page, and the wide layout keeps it outside the scrolling column.
        compose.onNodeWithText(activity.getString(R.string.back)).performClick()
        for ((format, firstStep) in
            listOf(
                R.string.all_you_can_draw to R.string.streak_help_setup,
                R.string.points_challenge to R.string.help_setup,
            )) {
            compose.waitUntil(10_000) { !viewModel().state.value.isLoading }
            compose.onNodeWithText(activity.getString(format)).performClick()
            compose.onNodeWithText(activity.getString(R.string.how_to_play)).performClick()
            compose.onNodeWithText(activity.getString(firstStep)).assertExists()
            val back = activity.getString(R.string.back)
            compose.onNode(hasContentDescription(back) or hasText(back)).performClick()
        }
        play()
        val model = viewModel()
        compose.onNodeWithTag("drawing_canvas").performTouchInput {
            down(topLeft)
            moveTo(center)
            cancel()
        }
        compose.runOnIdle {
            assertFalse(model.document.hasActiveStroke)
            assertFalse(model.document.isEmpty)
        }
        compose.onNodeWithText(activity.getString(R.string.undo)).performClick()
        compose.runOnIdle { assertTrue(model.document.isEmpty) }
        compose.onNodeWithTag("drawing_canvas").performTouchInput { click(center) }
        compose.onNodeWithText(activity.getString(R.string.clear)).performClick()
        compose.runOnIdle {
            assertTrue(model.document.isEmpty)
            assertTrue(model.state.value.guesses.isEmpty())
        }
        compose.onNodeWithText(activity.getString(R.string.skip)).performClick()
        compose.onNodeWithTag("result_title").assertTextEquals(activity.getString(R.string.skipped))
        compose.runOnIdle {
            val revision = model.document.revision
            model.begin(1f, 1f)
            model.point(10f, 10f)
            model.clear()
            model.undo()
            assertEquals(revision, model.document.revision)
        }
    }

    @Test
    fun lifecycleAndEndGame() {
        play()
        val model = viewModel()
        compose.onNodeWithTag("drawing_canvas").performTouchInput { click(center) }
        var target = ""
        var strokes = model.document.snapshot()
        compose.runOnIdle {
            target = model.state.value.target
            strokes = model.document.snapshot()
        }
        compose.activityRule.scenario.recreate()
        compose.waitForIdle()
        assertSame(model, viewModel())
        compose.runOnIdle {
            assertEquals(target, model.state.value.target)
            assertEquals(strokes.strokes, model.document.snapshot().strokes)
        }
        // Recreating the Activity mid-drawing counts as leaving: the clock waits for Resume.
        compose.onNodeWithTag("paused_dialog").assertExists()
        compose.onNodeWithTag("continue_round").performClick()
        compose.activityRule.scenario.moveToState(Lifecycle.State.CREATED)
        val pausedTime = model.state.value.elapsedMilliseconds
        Thread.sleep(600)
        assertEquals(pausedTime, model.state.value.elapsedMilliseconds)
        compose.activityRule.scenario.moveToState(Lifecycle.State.RESUMED)
        compose.waitForIdle()
        compose.onNodeWithTag("paused_dialog").assertExists()
        Thread.sleep(600)
        assertEquals(pausedTime, model.state.value.elapsedMilliseconds)
        compose.onNodeWithTag("continue_round").performClick()
        compose.runOnIdle { assertTrue(model.state.value.isDrawingEnabled) }
        // The end-game question works as a pause menu.
        compose.onNodeWithContentDescription("Leave game").performClick()
        compose.runOnIdle { assertTrue(model.state.value.isPaused) }
        val modalTime = model.state.value.roundTimeLeftMs
        Thread.sleep(600)
        compose.runOnIdle { assertEquals(modalTime, model.state.value.roundTimeLeftMs) }
        compose.activityRule.scenario.recreate()
        compose.onNodeWithText("Resume").assertExists()
        compose.runOnIdle { assertTrue(model.state.value.isPaused) }
        compose.onNodeWithText("Resume").performClick()
        compose.runOnIdle { assertFalse(model.state.value.isPaused) }
        compose.onNodeWithTag("drawing_canvas").assertExists()
        compose.onNodeWithContentDescription("Leave game").performClick()
        compose.onNodeWithText("End Game").performClick()
        compose.onNodeWithTag("play").assertExists()
        compose.runOnIdle {
            assertTrue(model.document.isEmpty)
            assertTrue(model.state.value.roundResults.isEmpty())
        }
    }
}
