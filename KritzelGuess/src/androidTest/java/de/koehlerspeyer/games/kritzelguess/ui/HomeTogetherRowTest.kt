/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.DeviceConfigurationOverride
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.FontScale
import androidx.compose.ui.test.Locales
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.then
import androidx.compose.ui.text.intl.LocaleList
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import androidx.compose.ui.unit.width
import androidx.test.platform.app.InstrumentationRegistry
import de.koehlerspeyer.games.kritzelguess.R
import de.koehlerspeyer.games.kritzelguess.ui.theme.KritzelGuessTheme
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

/** The picture journey shares a row with playing together, and only where Home may offer it. */
@OptIn(ExperimentalTestApi::class)
class HomeTogetherRowTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun storeBuildsKeepOneButton() {
        compose.setContent {
            KritzelGuessTheme { TogetherRow(onJourney = null, isJourneyEnabled = true, onTogether = {}) }
        }
        compose.onNodeWithTag("journey_open").assertDoesNotExist()
        compose.onNodeWithTag("play_together").assertIsEnabled()
    }

    @Test
    fun journeyWaitsForTheModel() {
        var isEnabled by mutableStateOf(false)
        val opened = mutableListOf<String>()
        compose.setContent {
            KritzelGuessTheme {
                TogetherRow(
                    onJourney = { opened += "journey" },
                    isJourneyEnabled = isEnabled,
                    onTogether = { opened += "together" },
                )
            }
        }
        compose.onNodeWithTag("journey_open").assertIsNotEnabled()
        compose.onNodeWithTag("play_together").assertIsEnabled().performClick()
        compose.runOnIdle { isEnabled = true }
        compose.onNodeWithTag("journey_open").assertIsEnabled().performClick()
        assertEquals(listOf("together", "journey"), opened)
    }

    @Test
    fun bothLabelsStayWhole() {
        var language by mutableStateOf("en")
        compose.setContent {
            DeviceConfigurationOverride(
                DeviceConfigurationOverride.FontScale(1f) then
                    DeviceConfigurationOverride.Locales(LocaleList(language)),
            ) {
                KritzelGuessTheme {
                    Column(Modifier.width(S25_ROW)) {
                        TogetherRow(onJourney = {}, isJourneyEnabled = true, onTogether = {})
                    }
                }
            }
        }
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val problems =
            context.resources.getStringArray(R.array.supported_language_tags).flatMap { tag ->
                compose.runOnIdle { language = tag }
                val journey = compose.onNodeWithTag("journey_open").getBoundsInRoot()
                val together = compose.onNodeWithTag("play_together").getBoundsInRoot()
                assertEquals("[$tag] Both buttons are as high", journey.height.value, together.height.value, 1f)
                assertTrue("[$tag] Touch target", minOf(a = journey.height, b = journey.width) >= 47.5.dp)
                compose.textLayouts().filter { it.isCut() }.map { "[$tag] ${it.layoutInput.text} is cut off" } +
                    compose.brokenWords(Locale.forLanguageTag(tag)).map { "[$tag] $it breaks a word" }
            }
        assertTrue(problems.joinToString(separator = "\n", prefix = "\n"), problems.isEmpty())
    }

    private companion object {
        // What Home's card leaves for its buttons on a 360 dp wide phone.
        val S25_ROW = 272.dp
    }
}
