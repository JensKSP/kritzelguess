/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.DeviceConfigurationOverride
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.FontScale
import androidx.compose.ui.test.ForcedSize
import androidx.compose.ui.test.Locales
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.then
import androidx.compose.ui.text.intl.LocaleList
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import de.koehlerspeyer.games.kritzelguess.ui.theme.KritzelGuessTheme
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalTestApi::class)
class MultiplayerHelpLayoutTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun compactHeaderKeepsHelpUsable() {
        val size = DpSize(width = 320.dp, height = 712.dp)
        compose.setContent {
            DeviceConfigurationOverride(
                DeviceConfigurationOverride.ForcedSize(size) then
                    DeviceConfigurationOverride.FontScale(2f) then
                    DeviceConfigurationOverride.Locales(LocaleList("fr")),
            ) {
                KritzelGuessTheme {
                    Box(Modifier.fillMaxSize().testTag("help_viewport")) {
                        HowToPlayScreen(isDemo = false, isAllYouCanDraw = false, onBack = {})
                    }
                }
            }
        }
        val help = compose.onNodeWithTag("multiplayer_help").assertIsDisplayed()
        val bounds = help.fetchSemanticsNode().boundsInRoot
        val viewport = compose.onNodeWithTag("help_viewport").fetchSemanticsNode().boundsInRoot
        val minimumWidth = viewport.width * (40.dp / size.width)
        assertTrue("Help icon must remain fully visible: $bounds in $viewport", bounds.width + 1f >= minimumWidth)
        assertTrue("Help must fit the viewport", bounds.left >= viewport.left && bounds.right <= viewport.right)
        help.performTouchInput { click() }
        compose.onNodeWithTag("multiplayer_help_dialog").assertIsDisplayed()
        compose.onNodeWithTag("multiplayer_help_close").performClick()
    }
}
