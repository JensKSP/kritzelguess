/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.lifecycle.ViewModelProvider
import de.koehlerspeyer.games.kritzelguess.data.PlayPreferences
import de.koehlerspeyer.games.kritzelguess.game.GameFormat
import de.koehlerspeyer.games.kritzelguess.game.GameMode
import de.koehlerspeyer.games.kritzelguess.game.GameViewModel
import de.koehlerspeyer.games.kritzelguess.game.multiplayer.MultiplayerSettings
import de.koehlerspeyer.games.kritzelguess.ml.DrawingDifficulty
import de.koehlerspeyer.games.kritzelguess.ui.QuickGame
import java.text.NumberFormat
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.rules.RuleChain

class LocalGameSetupTest {
    private val compose = createAndroidComposeRule<MainActivity>()
    @get:Rule val rules: RuleChain = RuleChain.outerRule(DefaultPlaySettingsRule()).around(compose)

    private fun game() = ViewModelProvider(compose.activity)[GameViewModel::class.java]

    @After
    fun finishGame() {
        compose.runOnIdle { game().home() }
    }

    @Test
    fun mixedTimesAndReplay() {
        compose.waitUntil(10_000) { !game().state.value.isLoading }
        tap("options_button")
        compose.onNodeWithTag("mode_increasing").assertDoesNotExist()
        compose.onNodeWithTag("round_duration").performScrollTo().performSemanticsAction(SemanticsActions.SetProgress) {
            it(25f)
        }
        val locale = compose.activity.resources.configuration.locales[0]
        val seconds = NumberFormat.getNumberInstance(locale).format(11.25)
        compose.onNodeWithText(compose.activity.getString(R.string.drawing_seconds, seconds)).assertExists()
        compose.tapPageBack()
        compose.openQuickGame(QuickGame.POINTS)
        tap("mode_increasing")
        tap("confirm_difficulty")
        compose.waitUntil(10_000) { game().state.value.isRoundStartEnabled }
        tap("start_round")
        listOf(15_000L, 11_250L, 7_500L).forEachIndexed { index, duration ->
            compose.waitUntil(10_000) { game().state.value.isDrawingEnabled }
            assertEquals(duration, game().state.value.roundDurationMs)
            compose.onNodeWithText(compose.activity.getString(R.string.skip)).performClick()
            val next = if (index == 2) R.string.view_summary else R.string.next_round
            compose.onNodeWithText(compose.activity.getString(next)).performClick()
        }
        compose.onNodeWithText(compose.activity.getString(R.string.play_again)).performScrollTo().performClick()
        compose.onNodeWithTag("mode_increasing").assertIsSelected()
        tap("mode_medium")
        tap("confirm_difficulty")
        compose.waitUntil(10_000) { game().state.value.isRoundStartEnabled }
        assertEquals(11_250L, game().state.value.roundDurationMs)
        assertEquals(GameMode.MEDIUM, game().state.value.gameMode)
    }

    @Test
    fun separateModesSurviveRestart() {
        compose.waitUntil(10_000) { !game().state.value.isLoading }
        compose.openQuickGame(QuickGame.TURNS)
        tap("mode_random")
        tap("confirm_players")
        compose.waitUntil(10_000) { game().state.value.isRoundStartEnabled }
        compose.runOnIdle { game().home() }
        compose.openQuickGame(QuickGame.STREAK)
        tap("mode_difficult")
        compose.activityRule.scenario.recreate()
        compose.onNodeWithTag("mode_difficult").assertIsSelected()
        tap("confirm_difficulty")
        compose.waitUntil(10_000) { game().state.value.isRoundStartEnabled }
        compose.runOnIdle { game().home() }
        compose.openQuickGames()
        tap("high_scores")
        tap("mode_easy")
        compose.onNodeWithTag("mode_easy").assertIsSelected()
        // Home has the scores of both games. Only All you can draw keeps them by difficulty.
        tap("format_points_challenge")
        compose.onNodeWithTag("mode_easy").assertDoesNotExist()
        tap("format_all_you_can_draw")
        compose.onNodeWithTag("mode_difficult").assertIsSelected()
        compose.onNodeWithText(compose.activity.getString(R.string.close)).performClick()
        compose.openQuickGame(QuickGame.STREAK)
        compose.onNodeWithTag("mode_difficult").assertIsSelected()
        tap("mode_medium")
        compose.onNodeWithText(compose.activity.getString(R.string.cancel_player_setup)).performClick()
        val saved = PlayPreferences(compose.activity).load()
        assertEquals(GameMode.RANDOM, saved.modes[GameFormat.POINTS_CHALLENGE])
        assertEquals(GameMode.DIFFICULT, saved.modes[GameFormat.ALL_YOU_CAN_DRAW])
        val fresh = compose.runOnIdle {
            ViewModelProvider(compose.activity, AppContainer(compose.activity).viewModelFactory)[
                "fresh", GameViewModel::class.java]
        }
        compose.waitUntil(15_000) { !fresh.state.value.isLoading }
        assertFalse(fresh.state.value.isDemo)
        assertNull(fresh.state.value.error)
        assertEquals(DrawingDifficulty.HARD, fresh.state.value.selectedModel)
        assertEquals(GameFormat.ALL_YOU_CAN_DRAW, fresh.state.value.format)
        assertEquals(GameMode.DIFFICULT, fresh.state.value.gameMode)
    }

    @Test
    fun interruptedPlayKeepsChoice() {
        compose.waitUntil(10_000) { !game().state.value.isLoading }
        val streak = GameFormat.ALL_YOU_CAN_DRAW
        compose.runOnIdle {
            game().setFormat(streak)
            game().setGameMode(GameMode.EASY)
        }
        compose.waitUntil(10_000) { !game().state.value.isLoading }
        compose.runOnIdle {
            PlayPreferences(compose.activity).saveMode(streak, GameMode.DIFFICULT)
            game().playAgain(listOf("Ada"), GameMode.DIFFICULT)
            game().home()
            assertEquals(GameMode.EASY, game().state.value.gameMode)
        }
        compose.openQuickGame(QuickGame.STREAK)
        compose.onNodeWithTag("mode_difficult").assertIsSelected()
    }

    @Test
    fun hostSettingsSeedNextGame() {
        val settings = MultiplayerSettings(mode = GameMode.RANDOM, timePercent = 150, rounds = 6)
        PlayPreferences(compose.activity).saveLobby(settings)
        val fresh = PlayPreferences(compose.activity)
        assertEquals(settings, fresh.lobbySettings())
        assertEquals(150, fresh.load().timePercent)
    }

    private fun tap(tag: String) {
        compose.onNodeWithTag(tag).performClick()
    }
}
