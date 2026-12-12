/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui

import android.graphics.Bitmap
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.DeviceConfigurationOverride
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.FontScale
import androidx.compose.ui.test.ForcedSize
import androidx.compose.ui.test.Locales
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.then
import androidx.compose.ui.text.intl.LocaleList
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.test.platform.app.InstrumentationRegistry
import de.koehlerspeyer.games.kritzelguess.R
import de.koehlerspeyer.games.kritzelguess.multiplayer.ConnectionVerification
import de.koehlerspeyer.games.kritzelguess.ui.theme.KritzelGuessTheme
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalTestApi::class)
class MultiplayerAccessScreenTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun translatedReasonsAndActions() {
        var locale by mutableStateOf("en")
        var step by mutableStateOf(GateStep.UNDERAGE)
        var retries = 0
        var backs = 0
        compose.setContent {
            DeviceConfigurationOverride(
                DeviceConfigurationOverride.ForcedSize(DpSize(width = 320.dp, height = 480.dp)) then
                    DeviceConfigurationOverride.FontScale(1.3f) then
                    DeviceConfigurationOverride.Locales(LocaleList(locale)),
            ) {
                KritzelGuessTheme {
                    key(locale, step) {
                        MultiplayerAccessScreen(step = step, onDismiss = { backs++ }, onRetry = { retries++ })
                    }
                }
            }
        }
        val reasons = listOf(GateStep.UNDERAGE, GateStep.VERIFY_PLAY, GateStep.PARENT_APPROVAL, GateStep.RETRY)
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val locales = context.resources.getStringArray(R.array.supported_language_tags)
        locales.forEach { language ->
            reasons.forEach { reason ->
                compose.runOnIdle {
                    locale = language
                    step = reason
                }
                compose.onNodeWithTag("multiplayer_access_parent_help").performScrollTo().assertIsDisplayed()
                compose.onNodeWithTag("age_status_${reason.name.lowercase()}").performScrollTo().assertIsDisplayed()
                compose.onNodeWithTag("age_check_retry").performScrollTo().assertIsDisplayed().performClick()
                compose.onNodeWithTag("multiplayer_access_back").performScrollTo().assertIsDisplayed().performClick()
            }
        }
        compose.runOnIdle {
            assertEquals(locales.size * reasons.size, retries)
            assertEquals(locales.size * reasons.size, backs)
        }
    }

    @Test
    fun hostChecksKnownPlayer() {
        var isApproved: Boolean? = null
        compose.setContent {
            DeviceConfigurationOverride(DeviceConfigurationOverride.Locales(LocaleList("en"))) {
                KritzelGuessTheme {
                    JoinRequestDialog(ConnectionVerification(endpointId = "nearby", name = "Sam")) { isApproved = it }
                }
            }
        }
        compose.onNodeWithTag("multiplayer_join_request").assertExists()
        // The answers stay pinned below the scrolling text, so they are on screen without scrolling.
        compose.onNodeWithTag("multiplayer_cancel").assertIsDisplayed().performClick()
        compose.runOnIdle { assertEquals(false, isApproved) }
        compose.onNodeWithTag("multiplayer_confirm").assertIsDisplayed().performClick()
        compose.runOnIdle { assertEquals(true, isApproved) }
    }

    @Test
    fun englishBlockedScreen() {
        compose.setContent {
            DeviceConfigurationOverride(DeviceConfigurationOverride.Locales(LocaleList("en"))) {
                KritzelGuessTheme {
                    MultiplayerAccessScreen(step = GateStep.UNDERAGE, onDismiss = {}, onRetry = {})
                }
            }
        }
        compose.onNodeWithTag("age_check_retry").performScrollTo().assertIsDisplayed()
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val output = File(context.getExternalFilesDir("test-screenshots"), "multiplayer-underage.png")
        output.outputStream().use { stream ->
            compose
                .onNodeWithTag("multiplayer_access")
                .captureToImage()
                .asAndroidBitmap()
                .compress(Bitmap.CompressFormat.PNG, 100, stream)
        }
    }
}
