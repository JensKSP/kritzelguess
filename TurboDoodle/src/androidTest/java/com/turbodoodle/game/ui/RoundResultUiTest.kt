/*
 * Copyright (c) 2026 Jens Köhler <jens+turbodoodle@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package com.turbodoodle.game.ui

import androidx.activity.compose.setContent
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import com.turbodoodle.game.MainActivity
import com.turbodoodle.game.game.GamePhase
import com.turbodoodle.game.game.GameState
import com.turbodoodle.game.game.RoundOutcome
import com.turbodoodle.game.game.RoundResult
import com.turbodoodle.game.ui.theme.TurboDoodleTheme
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
            roundResults = listOf(RoundResult("cat", 4200, 950, RoundOutcome.RECOGNIZED)),
        )

    @Test
    fun recognizedRoundAdvancesAfterConfiguredCountdown() {
        var advances = 0
        compose.mainClock.autoAdvance = false
        compose.activity.setContent {
            TurboDoodleTheme {
                RoundResultContent(recognized, 3, { advances++ }, {}, {})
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
    fun playerCanCancelAutomaticAdvance() {
        var advances = 0
        compose.mainClock.autoAdvance = false
        compose.activity.setContent {
            TurboDoodleTheme {
                RoundResultContent(recognized, 3, { advances++ }, {}, {})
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
