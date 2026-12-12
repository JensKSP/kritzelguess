/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui

import android.provider.Settings
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.DeviceConfigurationOverride
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.FontScale
import androidx.compose.ui.test.ForcedSize
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.then
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.test.platform.app.InstrumentationRegistry
import de.koehlerspeyer.games.kritzelguess.R
import de.koehlerspeyer.games.kritzelguess.multiplayer.NearbyRadioIssue
import de.koehlerspeyer.games.kritzelguess.ui.theme.KritzelGuessTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalTestApi::class)
class MultiplayerRadioPaneTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun settingsFollowDisabledRadios() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        var issue by mutableStateOf(NearbyRadioIssue.BOTH_OFF)
        val actions = mutableListOf<String>()
        var hasLeft = false
        compose.setContent {
            DeviceConfigurationOverride(
                DeviceConfigurationOverride.ForcedSize(DpSize(width = 320.dp, height = 480.dp)) then
                    DeviceConfigurationOverride.FontScale(1.3f),
            ) {
                KritzelGuessTheme {
                    MultiplayerRadioPane(issue = issue, onSettings = { actions.add(it) }, onLeave = { hasLeft = true })
                }
            }
        }
        val bluetooth = compose.onNodeWithText(context.getString(R.string.mp_bluetooth_settings))
        val wifi = compose.onNodeWithText(context.getString(R.string.mp_wifi_settings))
        compose.onNodeWithText(context.getString(R.string.mp_radios_off)).assertExists()
        bluetooth.performScrollTo().assertIsDisplayed().performClick()
        compose.runOnIdle { issue = NearbyRadioIssue.WIFI_OFF }
        bluetooth.assertDoesNotExist()
        compose.onNodeWithText(context.getString(R.string.mp_wifi_off)).assertExists()
        wifi.performScrollTo().assertIsDisplayed().performClick()
        compose.runOnIdle { issue = NearbyRadioIssue.BLUETOOTH_OFF }
        wifi.assertDoesNotExist()
        compose.onNodeWithText(context.getString(R.string.mp_bluetooth_off)).assertExists()
        bluetooth.performScrollTo().assertIsDisplayed()
        compose.runOnIdle { issue = NearbyRadioIssue.UNAVAILABLE }
        bluetooth.assertDoesNotExist()
        wifi.assertDoesNotExist()
        compose.onNodeWithText(context.getString(R.string.mp_radios_unavailable)).assertExists()
        compose
            .onNodeWithText(context.getString(R.string.mp_leave))
            .performScrollTo()
            .assertIsDisplayed()
            .performClick()
        compose.runOnIdle {
            assertEquals(listOf(Settings.ACTION_BLUETOOTH_SETTINGS, Settings.ACTION_WIFI_SETTINGS), actions)
            assertTrue(hasLeft)
        }
    }
}
