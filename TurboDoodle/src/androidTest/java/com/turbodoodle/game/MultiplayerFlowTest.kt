/*
 * Copyright (c) 2026 Jens Köhler <jens+turbodoodle@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package com.turbodoodle.game

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.lifecycle.ViewModelProvider
import com.turbodoodle.game.data.HighScoreRepository
import com.turbodoodle.game.data.PlayerRepository
import com.turbodoodle.game.game.*
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Rule
import org.junit.Test

class MultiplayerFlowTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()

    private fun vm() = ViewModelProvider(compose.activity)[GameViewModel::class.java]

    @Before
    fun resetSetupAndLeaderboard() {
        compose.activity.getSharedPreferences("players", 0).edit().clear().commit()
        // An empty leaderboard lets even a skipped game verify automatic name submission.
        compose.activity.getSharedPreferences("high_scores", 0).edit().clear().putBoolean("initialized", true).commit()
        compose.activityRule.scenario.recreate()
        compose.waitUntil(10000) { !vm().state.value.loading }
    }

    @After
    fun clearPreferences() {
        compose.activity.getSharedPreferences("players", 0).edit().clear().commit()
        compose.activity.getSharedPreferences("high_scores", 0).edit().clear().commit()
    }

    @Test
    fun defaultSoloSetupCanBeConfirmedAndScoreUsesTheSavedName() {
        compose.onNodeWithTag("play").performScrollTo().performClick()
        compose.onNodeWithTag("player_count_1").assertIsSelected()
        compose.onNodeWithTag("player_name_1").assertDoesNotExist()
        compose.onNodeWithTag("confirm_players").performClick()
        compose.waitUntil(10000) { vm().state.value.roundStartEnabled }
        compose.onNodeWithTag("start_round").performClick()
        repeat(3) { round ->
            compose.waitUntil(10000) { vm().state.value.drawingEnabled }
            compose.onNodeWithText("Skip").performClick()
            compose.onNodeWithText(if (round == 2) "View Summary" else "Next Round").performClick()
        }
        compose.onNodeWithText("Play Again").assertExists()
        compose.runOnIdle {
            assertEquals("Player 1", HighScoreRepository(compose.activity).load().single().name)
        }
    }

    @Test
    fun fourPlayersTakeTwelveTurnsAndReplayRestoresAllNames() {
        compose.runOnIdle { vm().setGameMode(GameMode.EASY) }
        compose.waitUntil(10000) { !vm().state.value.loading }
        compose.onNodeWithTag("play").performScrollTo().performClick()
        compose.onNodeWithTag("player_count_4").performClick()
        val names = listOf("Ada", "Ben", "Cleo", "Dan")
        names.forEachIndexed { index, name ->
            compose.onNodeWithTag("player_name_$index").performScrollTo().performTextReplacement(name)
        }
        // Configuration changes must keep an unconfirmed setup draft.
        compose.activityRule.scenario.recreate()
        compose.onNodeWithTag("player_count_4").performScrollTo().assertIsSelected()
        names.forEachIndexed { index, name ->
            compose.onNodeWithTag("player_name_$index").performScrollTo().assertTextContains(name)
        }
        compose.onNodeWithTag("confirm_players").performClick()
        repeat(12) { turn ->
            compose.waitUntil(10000) { vm().state.value.roundStartEnabled }
            val name = names[turn % 4]
            compose.onNodeWithTag("player_handoff").assertTextEquals("Pass the device to $name")
            compose.onNodeWithTag("target").assertTextEquals("Hidden until Start")
            compose.runOnIdle {
                assertEquals(turn / 4 + 1, vm().state.value.currentRound)
                assertEquals(0L, vm().state.value.elapsedMilliseconds)
                assertTrue(vm().document.isEmpty)
            }
            compose.onNodeWithTag("start_round").performClick()
            compose.onNodeWithText("Skip").performClick()
            compose.onNodeWithText(if (turn == 11) "View Summary" else "Next Player").performClick()
        }
        names.indices.forEach { index ->
            compose.onNodeWithTag("player_score_$index").performScrollTo().assertExists()
        }
        compose.runOnIdle {
            assertEquals(12, vm().state.value.roundResults.size)
            assertEquals(names, HighScoreRepository(compose.activity).load().map { it.name })
        }
        compose.onNodeWithText("Play Again").performScrollTo().performClick()
        compose.onNodeWithTag("player_count_4").assertIsSelected()
        names.forEachIndexed { index, name ->
            compose.onNodeWithTag("player_name_$index").performScrollTo().assertTextContains(name)
        }
        compose.onNodeWithTag("player_count_1").performScrollTo().performClick()
        compose.onNodeWithTag("confirm_players").performClick()
        compose.runOnIdle { assertEquals(listOf("Ada"), vm().state.value.players) }
        assertEquals(names, PlayerRepository(compose.activity).load().names)
    }

    @Test
    fun setupRejectsBlankNamesAndCancelDoesNotSaveEdits() {
        compose.onNodeWithTag("play").performScrollTo().performClick()
        compose.onNodeWithTag("player_name_0").performTextReplacement("   ")
        compose.onNodeWithTag("confirm_players").assertIsNotEnabled()
        compose.onNodeWithTag("player_name_0").performTextReplacement("abcdefghijklmnopqrst")
        compose.onNodeWithTag("player_name_0").assertTextContains("abcdefghijklmnop")
        compose.onNodeWithText("Cancel").performClick()
        compose.runOnIdle {
            assertEquals(AppRoute.Home, vm().state.value.route)
            assertEquals(PlayerSetup(), PlayerRepository(compose.activity).load())
        }
    }
}
