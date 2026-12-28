/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ComposeTimeoutException
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertContentDescriptionEquals
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.text.TextRange
import androidx.lifecycle.ViewModelProvider
import de.koehlerspeyer.games.kritzelguess.data.HighScoreRepository
import de.koehlerspeyer.games.kritzelguess.data.PlayerProfile
import de.koehlerspeyer.games.kritzelguess.data.PlayerRepository
import de.koehlerspeyer.games.kritzelguess.game.AppRoute
import de.koehlerspeyer.games.kritzelguess.game.GameViewModel
import de.koehlerspeyer.games.kritzelguess.game.PlayerSetup
import de.koehlerspeyer.games.kritzelguess.multiplayer.PlayerSymbol
import de.koehlerspeyer.games.kritzelguess.ui.QuickGame
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.RuleChain

class MultiplayerFlowTest {
    private val compose = createAndroidComposeRule<MainActivity>()
    @get:Rule val rules: RuleChain = RuleChain.outerRule(DefaultPlaySettingsRule()).around(compose)

    private fun viewModel() = ViewModelProvider(compose.activity)[GameViewModel::class.java]

    @Before
    fun resetSetupAndLeaderboard() {
        clearPreferences("players")
        // An empty leaderboard lets even a skipped game verify automatic name submission.
        compose.activity
            .getSharedPreferences(HighScoreRepository.PREFERENCES_NAME, 0)
            .edit()
            .clear()
            .putBoolean("initialized", true)
            .commit()
        compose.activityRule.scenario.recreate()
        compose.waitUntil(10_000) { !viewModel().state.value.isLoading }
    }

    @After
    fun clearPreferences() {
        clearPreferences("players")
        clearPreferences(HighScoreRepository.PREFERENCES_NAME)
    }

    private fun clearPreferences(name: String) {
        val preferences = compose.activity.getSharedPreferences(name, 0)
        preferences.edit().clear().commit()
    }

    @Test
    fun soloSetupUsesSavedName() {
        compose.openQuickGame(QuickGame.POINTS)
        // A game for one asks only for the difficulty.
        compose.onNodeWithTag("player_count_2").assertDoesNotExist()
        compose.onNodeWithTag("player_name_1").assertDoesNotExist()
        compose.onNodeWithTag("confirm_difficulty").performClick()
        compose.waitUntil(10_000) { viewModel().state.value.isRoundStartEnabled }
        compose.onNodeWithTag("start_round").performClick()
        val durations = listOf(60_000L, 45_000L, 30_000L)
        val classes = listOf(150, 300, 500)
        repeat(3) { round ->
            compose.waitUntil(10_000) { viewModel().state.value.isDrawingEnabled }
            compose.runOnIdle {
                assertEquals(durations[round], viewModel().state.value.roundDurationMs)
                assertEquals(classes[round], viewModel().catalog?.run { ids.size })
            }
            compose.onNodeWithText(compose.activity.getString(R.string.skip)).performClick()
            val next = if (round == 2) R.string.view_summary else R.string.next_round
            compose.onNodeWithText(compose.activity.getString(next)).performClick()
        }
        compose.onNodeWithText(compose.activity.getString(R.string.play_again)).assertExists()
        compose.runOnIdle {
            assertEquals(
                compose.activity.getString(R.string.player_number, 1),
                HighScoreRepository(compose.activity).load().single().name,
            )
        }
    }

    @Test
    fun fourPlayersAndReplay() {
        compose.runOnIdle {
            PlayerRepository(compose.activity).saveProfile(PlayerProfile("Ada", PlayerSymbol.HAT))
        }
        compose.activityRule.scenario.recreate()
        compose.waitUntil(10_000) { !viewModel().state.value.isLoading }
        compose.openQuickGame(QuickGame.TURNS)
        compose.onNodeWithTag("mode_easy").performScrollTo().performClick()
        compose.onNodeWithTag("player_count_4").performClick()
        val names = listOf("Ada", "Ben", "Cleo", "Dan")
        val guests = names.drop(1)
        // Player 1 is the profile; only guests have name fields.
        compose.onNodeWithTag("player_name_0").assertDoesNotExist()
        guests.forEachIndexed { index, name ->
            compose.onNodeWithTag("player_name_${index + 1}").performScrollTo().performTextReplacement(name)
        }
        // Configuration changes must keep an unconfirmed setup draft.
        compose.activityRule.scenario.recreate()
        compose.onNodeWithTag("player_count_4").performScrollTo().assertIsSelected()
        guests.forEachIndexed { index, name ->
            compose.onNodeWithTag("player_name_${index + 1}").performScrollTo().assertTextContains(name)
        }
        compose.onNodeWithTag("confirm_players").performClick()
        compose.onNodeWithTag("confirm_players").assertDoesNotExist()
        repeat(12) { turn ->
            awaitRoundStart(turn)
            val name = names[turn % 4]
            compose
                .onNodeWithTag("player_handoff")
                .assertTextEquals(compose.activity.getString(R.string.pass_to_player, name))
            compose
                .onNodeWithTag("target")
                .assertContentDescriptionEquals(compose.activity.getString(R.string.prompt_hidden))
            compose.runOnIdle {
                assertEquals(turn / 4 + 1, viewModel().state.value.currentRound)
                assertEquals(0L, viewModel().state.value.elapsedMilliseconds)
                assertTrue(viewModel().document.isEmpty)
            }
            compose.onNodeWithTag("start_round").performClick()
            compose.onNodeWithText(compose.activity.getString(R.string.skip)).performClick()
            val next = if (turn == 11) R.string.view_summary else R.string.next_player
            compose.onNodeWithText(compose.activity.getString(next)).performClick()
        }
        names.indices.forEach { index ->
            compose.onNodeWithTag("player_score_$index").performScrollTo().assertExists()
        }
        compose.runOnIdle {
            assertEquals(12, viewModel().state.value.roundResults.size)
            assertEquals(names, HighScoreRepository(compose.activity).load().map { it.name })
        }
        compose.onNodeWithText(compose.activity.getString(R.string.play_again)).performScrollTo().performClick()
        compose.onNodeWithTag("mode_easy").assertIsSelected()
        compose.onNodeWithTag("player_count_4").assertIsSelected()
        guests.forEachIndexed { index, name ->
            compose.onNodeWithTag("player_name_${index + 1}").performScrollTo().assertTextContains(name)
        }
        replayWithTwoThenAlone(names)
    }

    private fun replayWithTwoThenAlone(names: List<String>) {
        compose.onNodeWithTag("player_count_2").performScrollTo().performClick()
        compose.onNodeWithTag("confirm_players").performClick()
        compose.waitUntil(10_000) { viewModel().state.value.isRoundStartEnabled }
        compose.runOnIdle {
            assertEquals(names.take(2), viewModel().state.value.players)
            viewModel().home()
        }
        // A game alone in between keeps the group for the next time.
        compose.playAlone()
        compose.waitUntil(10_000) { viewModel().state.value.isRoundStartEnabled }
        compose.runOnIdle { assertEquals(listOf("Ada"), viewModel().state.value.players) }
        assertEquals(PlayerSetup(count = 2, guests = names.drop(1)), PlayerRepository(compose.activity).load())
    }

    // Start needs the game route, the waiting phase and a running clock. A timeout names the turn and what was missing.
    private fun awaitRoundStart(turn: Int) {
        try {
            compose.waitUntil(10_000) { viewModel().state.value.isRoundStartEnabled }
        } catch (timeout: ComposeTimeoutException) {
            val state = viewModel().state.value
            throw AssertionError(
                "Turn $turn cannot start: route=${state.route} phase=${state.phase} paused=${state.isPaused} " +
                    "held=${state.isResumeHeld} loading=${state.isLoading} error=${state.error.orEmpty()}",
                timeout,
            )
        }
    }

    @Test
    fun nameFocusSelectsAll() {
        compose.openQuickGame(QuickGame.TURNS)
        compose.onNodeWithTag("player_count_3").performClick()
        val firstGuest = compose.onNodeWithTag("player_name_1")
        firstGuest.performScrollTo().performTouchInput { click(center) }
        firstGuest.assert(
            SemanticsMatcher.expectValue(
                SemanticsProperties.TextSelectionRange,
                TextRange(start = 0, end = compose.activity.getString(R.string.player_number, 2).length),
            ),
        )
        firstGuest.performTextInput("Ada")
        compose.onNodeWithTag("player_name_2").performScrollTo().performTouchInput { click(center) }
        compose.onNodeWithTag("player_name_2").performTextInput("Ben")
        firstGuest.performScrollTo().performTouchInput { click(center) }
        firstGuest.assert(
            SemanticsMatcher.expectValue(SemanticsProperties.TextSelectionRange, TextRange(start = 0, end = 3)),
        )
        firstGuest.performTextInput("Cleo")
        firstGuest.performTextInput("!")
        compose.onNodeWithTag("confirm_players").performClick()
        compose.waitUntil(10_000) { viewModel().state.value.isRoundStartEnabled }
        compose.runOnIdle {
            val playerOne = compose.activity.getString(R.string.player_number, 1)
            assertEquals(listOf(playerOne, "Cleo!", "Ben"), viewModel().state.value.players)
            assertEquals(listOf("Cleo!", "Ben"), PlayerRepository(compose.activity).load().guests.take(2))
        }
    }

    @Test
    fun invalidSetupAndCancel() {
        compose.openQuickGame(QuickGame.TURNS)
        compose.onNodeWithTag("player_count_2").performClick()
        compose.onNodeWithTag("player_name_1").performTextReplacement("   ")
        compose.onNodeWithTag("confirm_players").assertIsNotEnabled()
        compose.onNodeWithTag("player_name_1").performTextReplacement("abcdefghijklmnopqrst")
        compose.onNodeWithTag("player_name_1").assertTextContains("abcdefghijklmnop")
        compose.onNodeWithText(compose.activity.getString(R.string.cancel_player_setup)).performClick()
        compose.runOnIdle {
            assertEquals(AppRoute.Home, viewModel().state.value.route)
            assertEquals(PlayerSetup(), PlayerRepository(compose.activity).load())
        }
    }
}
