/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui

import android.content.ContextWrapper
import android.content.Intent
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertWidthIsEqualTo
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.test.platform.app.InstrumentationRegistry
import de.koehlerspeyer.games.kritzelguess.game.GamePhase
import de.koehlerspeyer.games.kritzelguess.game.GameState
import de.koehlerspeyer.games.kritzelguess.ui.theme.KritzelGuessTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

// The settings column of the wide options panel at its narrowest, an 840 dp window.
private val NARROW_COLUMN = 144.dp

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

    @Test
    fun aCoveredScreenStaysSilent() {
        val owner = TestLifecycleOwner()
        lateinit var voice: PromptVoice
        compose.setContent {
            CompositionLocalProvider(LocalLifecycleOwner provides owner) {
                voice =
                    rememberPromptVoice(
                        isEnabled = true,
                        audio = GameAudioActions(onConnectionDefeat = {}, onWrongGuess = {}),
                    )
            }
        }
        val speaker = compose.runOnIdle { FakePromptSpeaker.latest }
        compose.runOnIdle {
            // Started but not resumed: another window covers the game, as when a Nearby round starts behind it.
            voice.announce("Katze")
            assertEquals(emptyList<Pair<String, Int>>(), speaker.readings.toList())
            owner.registry.currentState = Lifecycle.State.RESUMED
            voice.announce("Katze")
            assertEquals(listOf("Katze" to 2), speaker.readings.toList())
        }
    }

    @Test
    fun aBlockedInstallerFailsQuietly() {
        val context =
            object : ContextWrapper(InstrumentationRegistry.getInstrumentation().targetContext) {
                override fun startActivity(intent: Intent?) = throw SecurityException("restricted")
            }
        assertFalse(PromptVoice(FakePromptSpeaker(VoiceStatus.MISSING)).openInstaller(context))
    }

    @Test
    fun theSummaryStopsTheWord() {
        val speaker = FakePromptSpeaker()
        var state by
            mutableStateOf(
                GameState(
                    isLoading = false,
                    target = "cat",
                    phase = GamePhase.Recognized,
                    isPaused = false,
                    sessionId = 1,
                    roundId = 3,
                ),
            )
        compose.setContent {
            CompositionLocalProvider(LocalPromptVoice provides remember { PromptVoice(speaker) }) {
                rememberPromptFlash(state)
            }
        }
        val stops = compose.runOnIdle { speaker.stops }
        // After the last round's result, the summary keeps the round, and the word read again from it stops.
        compose.runOnIdle { state = state.copy(phase = GamePhase.GameComplete) }
        compose.runOnIdle { assertTrue(speaker.stops > stops) }
    }

    @Test
    fun aNarrowColumnStacksTheSwitch() {
        compose.setContent {
            KritzelGuessTheme {
                Column(Modifier.width(NARROW_COLUMN)) {
                    LanguageAndVoiceSettings(preferences(isOn = true) {}, isStacked = true)
                }
            }
        }
        compose.onNodeWithTag("language_setting").assertWidthIsEqualTo(NARROW_COLUMN)
        compose.onNodeWithTag("read_aloud_toggle").assertIsOn()
    }

    private fun preferences(isOn: Boolean, onChange: (Boolean) -> Unit) =
        HomePreferences(
            onTimePercent = {},
            onFormat = {},
            timePercent = 100,
            isMusicEnabled = true,
            onMusicEnabled = {},
            autoAdvanceSeconds = 0,
            onAutoAdvance = {},
            isReadAloudEnabled = isOn,
            onReadAloud = onChange,
        )
}

private class TestLifecycleOwner : LifecycleOwner {
    val registry = LifecycleRegistry.createUnsafe(this).apply { currentState = Lifecycle.State.STARTED }
    override val lifecycle: Lifecycle
        get() = registry
}
