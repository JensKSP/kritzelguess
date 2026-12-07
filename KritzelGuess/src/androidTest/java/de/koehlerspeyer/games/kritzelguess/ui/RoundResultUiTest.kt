/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui

import android.graphics.Bitmap
import androidx.activity.compose.setContent
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.assertContentDescriptionEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import de.koehlerspeyer.games.kritzelguess.MainActivity
import de.koehlerspeyer.games.kritzelguess.game.GamePhase
import de.koehlerspeyer.games.kritzelguess.game.GameState
import de.koehlerspeyer.games.kritzelguess.game.RoundOutcome
import de.koehlerspeyer.games.kritzelguess.game.RoundResult
import de.koehlerspeyer.games.kritzelguess.ml.DrawingDifficulty
import de.koehlerspeyer.games.kritzelguess.ui.theme.KritzelGuessTheme
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class RoundResultUiTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()

    private val recognized =
        GameState(
            phase = GamePhase.Recognized,
            currentRound = 1,
            totalRounds = 3,
            roundResults =
                listOf(
                    RoundResult(
                        target = "cat",
                        elapsedMilliseconds = 4200,
                        points = 950,
                        outcome = RoundOutcome.RECOGNIZED,
                    ),
                ),
        )

    @Test
    fun timeoutExampleAndContinue() {
        var advances = 0
        val timedOut =
            recognized.copy(
                phase = GamePhase.TurnFailed,
                target = "dog",
                selectedModel = DrawingDifficulty.EASY,
                roundResults =
                    listOf(
                        RoundResult(
                            target = "alarm_clock",
                            elapsedMilliseconds = 30_000,
                            points = 0,
                            outcome = RoundOutcome.TIMED_OUT,
                        ),
                    ),
            )
        compose.activity.setContent {
            KritzelGuessTheme {
                RoundResultContent(
                    state = timedOut,
                    autoAdvanceSeconds = 3,
                    actions = RoundResultActions(onNext = { advances++ }, onExit = {}, onHistory = {}),
                )
            }
        }
        compose.waitUntil(10_000) {
            compose.onAllNodes(hasTestTag("expected_doodle")).fetchSemanticsNodes().isNotEmpty()
        }
        compose
            .onNodeWithTag("expected_doodle")
            .assertIsDisplayed()
            .assertContentDescriptionEquals("Example drawing of Alarm clock")
        compose.onNodeWithTag("auto_advance_countdown").assertDoesNotExist()
        val screenshot = compose.onNode(isDialog()).captureToImage().asAndroidBitmap()
        File(compose.activity.getExternalFilesDir("test-screenshots"), "timeout-example.png").outputStream().use {
            screenshot.compress(Bitmap.CompressFormat.PNG, 100, it)
        }
        compose.onNodeWithTag("next_round_button").performScrollTo().performClick()
        compose.runOnIdle { assertEquals(1, advances) }
    }

    @Test
    fun successHasNoExample() {
        compose.activity.setContent {
            KritzelGuessTheme {
                RoundResultContent(
                    state = recognized,
                    autoAdvanceSeconds = 0,
                    actions = RoundResultActions(onNext = {}, onExit = {}, onHistory = {}),
                )
            }
        }
        compose.onNodeWithTag("expected_doodle").assertDoesNotExist()
    }

    @Test
    fun skipShowsExample() {
        val skipped =
            recognized.copy(
                phase = GamePhase.Skipped,
                roundResults =
                    listOf(
                        RoundResult(
                            target = "alarm_clock",
                            elapsedMilliseconds = 6_000,
                            points = 0,
                            outcome = RoundOutcome.SKIPPED,
                        ),
                    ),
            )
        compose.activity.setContent {
            KritzelGuessTheme {
                RoundResultContent(
                    state = skipped,
                    autoAdvanceSeconds = 3,
                    actions = RoundResultActions(onNext = {}, onExit = {}, onHistory = {}),
                )
            }
        }
        compose.waitUntil(10_000) {
            compose.onAllNodes(hasTestTag("expected_doodle")).fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithTag("expected_doodle").assertContentDescriptionEquals("Example drawing of Alarm clock")
        compose.onNodeWithTag("auto_advance_countdown").assertDoesNotExist()
    }

    @Test
    fun configuredAutoAdvance() {
        var advances = 0
        compose.mainClock.autoAdvance = false
        compose.activity.setContent {
            KritzelGuessTheme {
                RoundResultContent(
                    state = recognized,
                    autoAdvanceSeconds = 3,
                    actions = RoundResultActions(onNext = { advances++ }, onExit = {}, onHistory = {}),
                )
            }
        }
        compose.mainClock.advanceTimeByFrame()
        compose.waitForIdle()
        compose.onNodeWithTag("auto_advance_countdown").assertTextEquals("Next round in 3 s")
        compose.mainClock.advanceTimeBy(3200)
        compose.waitForIdle()
        compose.runOnIdle { assertEquals(1, advances) }
    }

    @Test
    fun cancelAutoAdvance() {
        var advances = 0
        compose.mainClock.autoAdvance = false
        compose.activity.setContent {
            KritzelGuessTheme {
                RoundResultContent(
                    state = recognized,
                    autoAdvanceSeconds = 3,
                    actions = RoundResultActions(onNext = { advances++ }, onExit = {}, onHistory = {}),
                )
            }
        }
        compose.mainClock.advanceTimeByFrame()
        compose.waitForIdle()
        compose.onNodeWithTag("cancel_auto_advance").performClick()
        compose.mainClock.advanceTimeBy(5000)
        compose.waitForIdle()
        compose.runOnIdle { assertEquals(0, advances) }
    }
}
