/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui

import android.os.Bundle
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.DeviceConfigurationOverride
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.Locales
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.text.intl.LocaleList
import androidx.test.platform.app.InstrumentationRegistry
import de.koehlerspeyer.games.kritzelguess.LocalPartyConfig
import de.koehlerspeyer.games.kritzelguess.R
import de.koehlerspeyer.games.kritzelguess.game.GameMode
import de.koehlerspeyer.games.kritzelguess.game.multiplayer.MultiplayerSettings
import de.koehlerspeyer.games.kritzelguess.selectLobbyMode
import de.koehlerspeyer.games.kritzelguess.ui.theme.KritzelGuessTheme
import java.text.NumberFormat
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalTestApi::class)
class LobbyTimeTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun nearbySelectsDifficultyChips() {
        var settings by mutableStateOf(MultiplayerSettings(timePercent = 200))
        compose.setContent {
            KritzelGuessTheme { SettingsDialog(settings, onSettings = { settings = it }, onDone = {}) }
        }
        for (requested in GameMode.entries) {
            compose.selectLobbyMode(requested)
            compose.runOnIdle { assertEquals(requested, settings.mode) }
        }
    }

    @Test
    fun settingsRequireEasy() {
        val args =
            Bundle().apply {
                putString("role", "host")
                putString("case", "settings")
                putString("players", "2")
                putString("runId", "timer")
            }
        for (requested in GameMode.entries.filterNot { it == GameMode.EASY }) {
            args.putString("mode", requested.name.lowercase())
            val error = assertThrows(IllegalArgumentException::class.java) { LocalPartyConfig(args) }
            assertEquals("The 120-second settings case requires Easy", error.message)
        }
    }

    @Test
    fun localizedTimePreview() {
        var language by mutableStateOf("en")
        compose.setContent {
            DeviceConfigurationOverride(DeviceConfigurationOverride.Locales(LocaleList(language))) {
                KritzelGuessTheme { DrawingTimeControl(percent = 150, onPercent = {}) }
            }
        }
        compose.onNodeWithText("67.5 s").assertExists()
        compose.runOnIdle { language = "de" }
        compose.onNodeWithText("67,5 s").assertExists()
    }

    @Test
    fun changingLevelsKeepsTheScale() {
        var settings by mutableStateOf(MultiplayerSettings())
        compose.setContent {
            KritzelGuessTheme { SettingsDialog(settings, onSettings = { settings = it }, onDone = {}) }
        }
        compose.onNodeWithTag("mode_increasing").assertIsSelected()
        compose.onNodeWithTag("mode_random").performScrollTo().performClick()
        compose.onNodeWithTag("round_duration").performScrollTo().performSemanticsAction(SemanticsActions.SetProgress) {
            it(150f)
        }
        val resources = InstrumentationRegistry.getInstrumentation().targetContext.resources
        val format = NumberFormat.getNumberInstance(resources.configuration.locales[0])
        listOf(90.0, 67.5, 45.0).forEach {
            compose.onNodeWithText(resources.getString(R.string.drawing_seconds, format.format(it))).assertExists()
        }
        compose.onNodeWithText(resources.getString(R.string.all_you_can_draw)).performScrollTo().performClick()
        compose.onNodeWithTag("mode_random").assertDoesNotExist()
        compose.onNodeWithTag("mode_medium").performScrollTo().performClick()
        compose.runOnIdle {
            assertEquals(GameMode.MEDIUM, settings.mode)
            assertEquals(150, settings.timePercent)
        }
    }
}
