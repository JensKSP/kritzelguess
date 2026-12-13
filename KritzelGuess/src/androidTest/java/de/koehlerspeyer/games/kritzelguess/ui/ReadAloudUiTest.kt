/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import de.koehlerspeyer.games.kritzelguess.ui.theme.KritzelGuessTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class ReadAloudUiTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun missingVoiceOffersADownload() {
        val speaker = FakePromptSpeaker(VoiceStatus.MISSING)
        var isOn by mutableStateOf(true)
        compose.setContent {
            CompositionLocalProvider(LocalPromptVoice provides remember { PromptVoice(speaker) }) {
                KritzelGuessTheme { Column { LanguageAndVoiceSettings(preferences(isOn) { isOn = it }) } }
            }
        }
        compose.onNodeWithTag("read_aloud_no_voice").assertIsDisplayed()
        compose.onNodeWithTag("install_voice").assertIsDisplayed()
        // Turned off, the setting needs no voice.
        compose.onNodeWithTag("read_aloud_toggle").performClick()
        compose.onNodeWithTag("install_voice").assertDoesNotExist()
        compose.runOnIdle {
            isOn = true
            speaker.status = VoiceStatus.READY
        }
        compose.onNodeWithTag("install_voice").assertDoesNotExist()
    }

    @Test
    fun musicDipsWhileTheWordIsRead() {
        val dips = mutableListOf<Boolean>()
        var isInterrupted by mutableStateOf(false)
        lateinit var voice: PromptVoice
        val audio =
            GameAudioActions(
                onConnectionDefeat = {},
                onWrongGuess = {},
                isInterrupted = { isInterrupted },
                duckLoop = { dips += it },
            )
        compose.setContent { voice = rememberPromptVoice(isEnabled = true, audio = audio) }
        val speaker = compose.runOnIdle { FakePromptSpeaker.latest }
        compose.runOnIdle { speaker.isSpeaking = true }
        compose.runOnIdle { assertEquals(true, dips.last()) }
        compose.runOnIdle { speaker.isSpeaking = false }
        compose.runOnIdle { assertEquals(false, dips.last()) }
        // A call stops the voice and keeps it quiet until it ends.
        val stops = speaker.stops
        compose.runOnIdle { isInterrupted = true }
        compose.runOnIdle {
            assertTrue(speaker.stops > stops)
            voice.announce("Katze")
            assertEquals(emptyList<Pair<String, Int>>(), speaker.readings.toList())
            isInterrupted = false
            voice.announce("Katze")
            assertEquals(listOf("Katze" to 2), speaker.readings.toList())
        }
    }

    private fun preferences(isOn: Boolean, onChange: (Boolean) -> Unit) =
        HomePreferences(
            onDuration = {},
            onFormat = {},
            onMode = {},
            isMusicEnabled = true,
            onMusicEnabled = {},
            autoAdvanceSeconds = 0,
            onAutoAdvance = {},
            isReadAloudEnabled = isOn,
            onReadAloud = onChange,
        )
}
