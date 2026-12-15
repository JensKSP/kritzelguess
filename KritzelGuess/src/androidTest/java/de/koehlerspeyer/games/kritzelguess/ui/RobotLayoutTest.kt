/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui

import androidx.activity.compose.setContent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.DeviceConfigurationOverride
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.ForcedSize
import androidx.compose.ui.test.Locales
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.then
import androidx.compose.ui.text.intl.LocaleList
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModelProvider
import de.koehlerspeyer.games.kritzelguess.AppContainer
import de.koehlerspeyer.games.kritzelguess.MainActivity
import de.koehlerspeyer.games.kritzelguess.R
import de.koehlerspeyer.games.kritzelguess.game.AppRoute
import de.koehlerspeyer.games.kritzelguess.game.GamePhase
import de.koehlerspeyer.games.kritzelguess.game.GameState
import de.koehlerspeyer.games.kritzelguess.game.GameViewModel
import de.koehlerspeyer.games.kritzelguess.game.RoundOutcome
import de.koehlerspeyer.games.kritzelguess.game.RoundResult
import de.koehlerspeyer.games.kritzelguess.ui.theme.KritzelGuessTheme
import org.junit.Rule
import org.junit.Test

/** The robot's remarks leave the controls, the warnings and the finished drawing their room. */
@OptIn(ExperimentalTestApi::class)
class RobotLayoutTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()

    private val game by lazy {
        ViewModelProvider(compose.activity, AppContainer(compose.activity).viewModelFactory)[GameViewModel::class.java]
    }

    // A short desktop window in French, where the hand-over with a long name takes the most lines.
    @Test
    fun startStaysReachable() {
        val name = "Maximilienne-Alexandrine"
        val waiting =
            GameState(
                route = AppRoute.Game,
                phase = GamePhase.WaitingToDraw,
                isPaused = false,
                players = listOf(name, "Bo"),
            )
        compose.activity.setContent {
            DeviceConfigurationOverride(
                DeviceConfigurationOverride.ForcedSize(DpSize(width = 700.dp, height = 300.dp)) then
                    DeviceConfigurationOverride.Locales(LocaleList("fr")),
            ) {
                KritzelGuessTheme { ReadyCard(waiting, game) }
            }
        }
        compose.onNodeWithTag("start_round").performScrollTo().assertIsDisplayed().assertHeightIsAtLeast(56.dp)
    }

    // The remark above the title can wrap in large text. It scrolls away with the title, so the warning stays readable.
    @Test
    fun leaveHeadingsScroll() {
        var isLocal by mutableStateOf(false)
        compose.activity.setContent {
            KritzelGuessTheme {
                if (isLocal) {
                    PauseDialogs(state = GameState(), viewModel = game, isMenuOpen = true, onMenu = {})
                } else {
                    LeaveDialog(isHost = true, onDismiss = {}, onLeave = {})
                }
            }
        }
        assertHeadingScrolls(R.string.mp_leave_title)
        compose.runOnIdle { isLocal = true }
        assertHeadingScrolls(R.string.end_title)
    }

    // A tablet turned after the cheer has left shows the whole drawing, not the same cheer again.
    @Test
    fun turnedDeviceCheersOnce() {
        var size by mutableStateOf(DpSize(width = 600.dp, height = 960.dp))
        compose.activity.setContent {
            DeviceConfigurationOverride(DeviceConfigurationOverride.ForcedSize(size)) {
                KritzelGuessTheme { RecognizedRound(game) }
            }
        }
        compose.onNodeWithTag("recognized_overlay").assertIsDisplayed()
        compose.mainClock.advanceTimeBy(CHEER_MS + FADE_MS)
        compose.onNodeWithTag("recognized_overlay").assertDoesNotExist()
        compose.runOnIdle { size = DpSize(width = 960.dp, height = 600.dp) }
        compose.onNodeWithTag("game_side_panel").assertIsDisplayed()
        compose.onNodeWithTag("recognized_overlay").assertDoesNotExist()
    }

    private fun assertHeadingScrolls(title: Int) {
        compose.onNodeWithText(compose.activity.getString(title)).assert(hasAnyAncestor(hasScrollAction()))
    }

    private companion object {
        const val FADE_MS = 500L
    }
}

@Composable
private fun RecognizedRound(game: GameViewModel) {
    val result =
        RoundResult(target = "cat", elapsedMilliseconds = 9_000, points = 500, outcome = RoundOutcome.RECOGNIZED)
    val state = GameState(target = "cat", phase = GamePhase.Recognized, isDemo = false, roundResults = listOf(result))
    GamePlayContent(
        presentation =
            GamePresentation(
                state = state,
                viewModel = game,
                revision = 0,
                isShowPrompt = false,
                isShowWrongGuess = false,
                isShowCheer = rememberCheer(state),
            ),
        onExit = {},
        onHistory = {},
    )
}
