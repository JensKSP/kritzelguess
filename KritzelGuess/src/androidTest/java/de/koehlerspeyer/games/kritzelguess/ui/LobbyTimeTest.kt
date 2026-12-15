/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import de.koehlerspeyer.games.kritzelguess.game.GameMode
import de.koehlerspeyer.games.kritzelguess.game.multiplayer.MultiplayerSettings
import de.koehlerspeyer.games.kritzelguess.partyMode
import de.koehlerspeyer.games.kritzelguess.selectLobbyMode
import de.koehlerspeyer.games.kritzelguess.ui.theme.KritzelGuessTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class LobbyTimeTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun nearbySelectsDifficultyChips() {
        var settings by mutableStateOf(MultiplayerSettings(timePercent = 200))
        compose.setContent {
            KritzelGuessTheme { SettingsDialog(settings, onSettings = { settings = it }, onDone = {}) }
        }
        for (requested in GameMode.entries) {
            compose.selectLobbyMode(partyMode("normal-points", requested))
            compose.runOnIdle { assertEquals(requested, settings.mode) }
            compose.selectLobbyMode(partyMode("settings", requested))
            compose.runOnIdle { assertEquals(GameMode.EASY, settings.mode) }
        }
    }

    @Test
    fun changingLevelsKeepsTheScale() {
        var settings by mutableStateOf(MultiplayerSettings())
        compose.setContent {
            KritzelGuessTheme {
                SettingsDialog(settings, onSettings = { settings = it }, onDone = {})
            }
        }
        compose.onNodeWithTag("mode_increasing").assertIsSelected()
        compose.onNodeWithTag("mode_random").performScrollTo().performClick()
        compose.onNodeWithTag("round_duration").performScrollTo().performSemanticsAction(SemanticsActions.SetProgress) {
            it(150f)
        }
        listOf("90 s", "67.5 s", "45 s").forEach { compose.onNodeWithText(it).assertExists() }
        compose.onNodeWithText("All you can draw").performScrollTo().performClick()
        compose.onNodeWithTag("mode_random").assertDoesNotExist()
        compose.onNodeWithTag("mode_medium").performScrollTo().performClick()
        compose.runOnIdle {
            assertEquals(GameMode.MEDIUM, settings.mode)
            assertEquals(150, settings.timePercent)
        }
    }
}
