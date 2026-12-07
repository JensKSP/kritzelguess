/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.DeviceConfigurationOverride
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.FontScale
import androidx.compose.ui.test.ForcedSize
import androidx.compose.ui.test.Locales
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.then
import androidx.compose.ui.text.intl.LocaleList
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import de.koehlerspeyer.games.kritzelguess.game.GameMode
import de.koehlerspeyer.games.kritzelguess.game.GameState
import de.koehlerspeyer.games.kritzelguess.ui.theme.KritzelGuessTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalTestApi::class)
class StreakHomeLayoutTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun portraitFitsAfterSelection() {
        val viewport = DpSize(width = 360.dp, height = 712.dp)
        compose.setContent {
            DeviceConfigurationOverride(
                DeviceConfigurationOverride.ForcedSize(viewport) then
                    DeviceConfigurationOverride.FontScale(1f) then
                    DeviceConfigurationOverride.Locales(LocaleList("de")),
            ) {
                var state by remember { mutableStateOf(GameState(isLoading = false)) }
                KritzelGuessTheme {
                    HomeScreen(
                        state = state,
                        actions = HomeActions(onPlay = {}, onHelp = {}, onAbout = {}, onHighScores = {}),
                        preferences =
                            HomePreferences(
                                onFormat = { state = state.copy(format = it, gameMode = GameMode.EASY) },
                                onMode = { state = state.copy(gameMode = it) },
                                onDuration = {},
                                isMusicEnabled = true,
                                onMusicEnabled = {},
                                autoAdvanceSeconds = 0,
                                onAutoAdvance = {},
                            ),
                    )
                }
            }
        }
        compose.onNodeWithText("All you can draw").performClick()
        compose.onNodeWithTag("mode_difficult").performClick()
        compose.onNodeWithText("Alle 500 Begriffe · 30 Sekunden").assertIsDisplayed()
        val axis = SemanticsProperties.VerticalScrollAxisRange
        val scroll = compose.onNode(SemanticsMatcher.keyIsDefined(axis)).fetchSemanticsNode().config[axis]
        compose.runOnIdle { assertEquals("Home menu scroll range", 0f, scroll.maxValue(), 0f) }
        listOf("mode_easy", "mode_medium", "mode_difficult", "play", "high_scores", "music_toggle", "about").forEach {
            compose.onNodeWithTag(it).assertIsDisplayed()
        }
        compose.onNodeWithText("Optionen").assertIsDisplayed()
    }
}
