/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui

import androidx.activity.compose.setContent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.test.DeviceConfigurationOverride
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.ForcedSize
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModelProvider
import de.koehlerspeyer.games.kritzelguess.AppContainer
import de.koehlerspeyer.games.kritzelguess.MainActivity
import de.koehlerspeyer.games.kritzelguess.game.GamePhase
import de.koehlerspeyer.games.kritzelguess.game.GameState
import de.koehlerspeyer.games.kritzelguess.game.GameViewModel
import de.koehlerspeyer.games.kritzelguess.game.multiplayer.MultiplayerMatchPhase
import de.koehlerspeyer.games.kritzelguess.game.multiplayer.MultiplayerMatchPlayer
import de.koehlerspeyer.games.kritzelguess.game.multiplayer.MultiplayerMatchState
import de.koehlerspeyer.games.kritzelguess.game.multiplayer.MultiplayerOutcome
import de.koehlerspeyer.games.kritzelguess.game.multiplayer.MultiplayerRound
import de.koehlerspeyer.games.kritzelguess.game.multiplayer.MultiplayerRoundResult
import de.koehlerspeyer.games.kritzelguess.game.multiplayer.MultiplayerSettings
import de.koehlerspeyer.games.kritzelguess.game.multiplayer.MultiplayerUiState
import de.koehlerspeyer.games.kritzelguess.ml.DrawingDifficulty
import de.koehlerspeyer.games.kritzelguess.ui.theme.KritzelGuessTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalTestApi::class)
class NetworkRecognitionLayoutTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()

    @Test
    fun hostConfirmationNeverGrowsUi() {
        val sizes = listOf(DpSize(width = 360.dp, height = 697.dp), DpSize(width = 1000.dp, height = 600.dp))
        sizes.forEach { size -> verifyLayout(size) }
    }

    private fun verifyLayout(size: DpSize) {
        var state by
            mutableStateOf(GameState(target = "cat", phase = GamePhase.Drawing, isDemo = false, isNetworkGame = true))
        var match by mutableStateOf(match())
        compose.activity.setContent {
            DeviceConfigurationOverride(DeviceConfigurationOverride.ForcedSize(size)) {
                val game =
                    ViewModelProvider(compose.activity, AppContainer(compose.activity).viewModelFactory)[
                        GameViewModel::class.java]
                KritzelGuessTheme {
                    GamePlayContent(
                        presentation =
                            GamePresentation(
                                state = state,
                                viewModel = game,
                                revision = 0,
                                isShowPrompt = false,
                                isShowWrongGuess = false,
                                isShowCheer = state.phase == GamePhase.Recognized,
                            ),
                        onExit = {},
                        onHistory = {},
                        extras =
                            multiplayerDrawingExtras(
                                state = state,
                                match = match,
                                ui = MultiplayerUiState(match = match),
                                selfId = "me",
                            ),
                    )
                }
            }
        }
        compose.waitForIdle()
        val before = bounds()
        assertTrue(before.containsKey("drawing_canvas"))
        compose.runOnIdle { state = state.copy(phase = GamePhase.Recognized) }
        compose.waitForIdle()
        assertEquals("Pending host confirmation changed drawing space: $size", before, bounds())
        compose.runOnIdle {
            match =
                match.copy(
                    phase = MultiplayerMatchPhase.COLLECTING,
                    round =
                        match.round?.copy(
                            results =
                                listOf(
                                    MultiplayerRoundResult(
                                        playerId = "me",
                                        outcome = MultiplayerOutcome.RECOGNIZED,
                                        elapsedMs = 1000,
                                    ),
                                ),
                        ),
                )
        }
        compose.onNodeWithTag("multiplayer_recognized").assertIsDisplayed()
        assertEquals("Confirmed recognition changed drawing space: $size", before, bounds())
    }

    private fun bounds(): Map<String, Rect> =
        listOf("drawing_canvas", "game_header_panel", "game_tools_panel", "game_side_panel")
            .mapNotNull { tag ->
                compose.onAllNodesWithTag(tag).fetchSemanticsNodes().singleOrNull()?.let { tag to it.boundsInRoot }
            }
            .toMap()

    private fun match(): MultiplayerMatchState =
        MultiplayerMatchState(
            matchId = "match",
            settings = MultiplayerSettings(),
            players =
                listOf(
                    MultiplayerMatchPlayer(id = "me", name = "Ada"),
                    MultiplayerMatchPlayer(id = "friend", name = "Bo"),
                ),
            phase = MultiplayerMatchPhase.DRAWING,
            round =
                MultiplayerRound(
                    number = 1,
                    targetId = "cat",
                    difficulty = DrawingDifficulty.EASY,
                    durationMs = 60_000,
                    participantIds = listOf("me", "friend"),
                ),
        )
}
