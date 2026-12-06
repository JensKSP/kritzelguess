/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess

import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.click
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
        compose.onNodeWithTag("start_round").performClick()
        compose.onNodeWithTag("drawing_canvas").assertExists()
    }

    @Test
    fun helpUndoAndResultLock() {
        compose.onNodeWithTag("about").performScrollTo().performClick()
        compose.onNodeWithTag("app_author").assertTextEquals("Author: Jens Köhler")
        compose
            .onNodeWithTag("app_version")
            .assertTextEquals("Version ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})")
        compose.onNodeWithText("Build:", substring = true).assertExists()
        compose.onNodeWithText("Libraries, models & licenses").assertExists()
        compose.onNodeWithText("Back").performScrollTo().performClick()
        compose.onNodeWithText("How to Play").performClick()
        compose.onNodeWithText(compose.activity.getString(R.string.help_setup_title)).assertExists()
        // Phones page through the guide instead of scrolling, so Back is always on screen.
        compose.onNodeWithText("Back").performClick()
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
        compose.onNodeWithText("Undo").performClick()
        compose.runOnIdle { assertTrue(model.document.isEmpty) }
        compose.onNodeWithTag("drawing_canvas").performTouchInput { click(center) }
        compose.onNodeWithText("Clear").performClick()
        compose.runOnIdle {
            assertTrue(model.document.isEmpty)
            assertTrue(model.state.value.guesses.isEmpty())
        }
        compose.onNodeWithText("Skip").performClick()
        compose.onNodeWithTag("result_title").assertTextEquals("Skipped")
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
        compose.activityRule.scenario.moveToState(Lifecycle.State.CREATED)
        val pausedTime = model.state.value.elapsedMilliseconds
        Thread.sleep(600)
        assertEquals(pausedTime, model.state.value.elapsedMilliseconds)
        compose.activityRule.scenario.moveToState(Lifecycle.State.RESUMED)
        compose.waitForIdle()
        compose.onNodeWithContentDescription("Leave game").performClick()
        compose.onNodeWithText("Resume").performClick()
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
