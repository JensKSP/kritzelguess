/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.speech.tts.TextToSpeech
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import de.koehlerspeyer.games.kritzelguess.R

// Twice at the start of a round, so a child who missed the word the first time still hears it.
private const val ROUND_START_READINGS = 2
private const val TTS_SETTINGS = "com.android.settings.TTS_SETTINGS"

/**
 * The prompt's voice for the screens of one app composition. Without a speaker, as in previews, or with reading aloud
 * turned off, prompts stay silent and no speaker button shows. Compose follows its properties.
 */
@Stable
internal class PromptVoice(
    private val speaker: PromptSpeaker? = null,
    private val isInterrupted: () -> Boolean = { false },
) {
    /** A voice for the words on screen is installed, so the speaker button shows. */
    val isAvailable: Boolean
        get() = speaker?.status == VoiceStatus.READY

    /** Reading aloud is on, but the device has no voice for the words on screen. */
    val isMissing: Boolean
        get() = speaker?.status == VoiceStatus.MISSING

    val isSpeaking: Boolean
        get() = speaker?.isSpeaking == true

    /** Reads a round's new prompt as its card appears. */
    fun announce(word: String) = read(word, ROUND_START_READINGS)

    /** Reads the prompt once more, as when the player taps the speaker. */
    fun repeat(word: String) = read(word, 1)

    fun stop() {
        speaker?.stop()
    }

    /**
     * Opens the speech engine's page for downloading voices, or Android's speech settings where the engine has none.
     * The player returns to the game with Back. False if the device has neither or does not let the game open them.
     */
    fun openInstaller(context: Context): Boolean {
        val install = Intent(TextToSpeech.Engine.ACTION_INSTALL_TTS_DATA)
        // With the engine named, Android opens its page at once instead of asking which installed engine to use.
        val engine = speaker?.enginePackage?.let { Intent(install).setPackage(it) }
        return listOfNotNull(engine, install, Intent(TTS_SETTINGS)).any { intent ->
            try {
                context.startActivity(intent)
                true
            } catch (_: ActivityNotFoundException) {
                false
            } catch (_: SecurityException) {
                false
            }
        }
    }

    // Like the game's other sounds, the voice stays quiet during a call, while another app has paused them and while
    // the game is not in front.
    private fun read(word: String, times: Int) {
        if (!isInterrupted()) speaker?.speak(word, times)
    }
}

internal val LocalPromptVoice = staticCompositionLocalOf { PromptVoice() }

/**
 * Starts the speech engine while reading aloud is on, in the language of the words on screen. While the word is read
 * the music dips, and it stops with a call, with the app leaving the screen or when the setting is turned off.
 */
@Composable
internal fun rememberPromptVoice(isEnabled: Boolean, audio: GameAudioActions): PromptVoice {
    val context = LocalContext.current
    val currentAudio by rememberUpdatedState(audio)
    // DisposableEffect closes this speaker with the composition or when reading aloud is turned off.
    val speaker = remember(isEnabled) { if (isEnabled) PromptSpeech.create(context) else null }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    DisposableEffect(speaker, lifecycle) {
        val observer = LifecycleEventObserver { _, event ->
            // The player may have installed a voice in the engine's settings meanwhile.
            if (event == Lifecycle.Event.ON_RESUME) speaker?.refreshVoices()
            if (event == Lifecycle.Event.ON_PAUSE) speaker?.stop()
        }
        lifecycle.addObserver(observer)
        onDispose {
            lifecycle.removeObserver(observer)
            speaker?.close()
        }
    }
    val language = stringResource(R.string.speech_language)
    LaunchedEffect(speaker, language) { speaker?.selectLanguage(language) }
    val isSpeaking = speaker?.isSpeaking == true
    LaunchedEffect(isSpeaking) { currentAudio.duckLoop(isSpeaking) }
    val isInterrupted = audio.isInterrupted()
    LaunchedEffect(speaker, isInterrupted) { if (isInterrupted) speaker?.stop() }
    return remember(speaker, lifecycle) {
        PromptVoice(speaker) {
            // A Nearby round may start behind another window, as its shared clock keeps running.
            currentAudio.isInterrupted() || !lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)
        }
    }
}
