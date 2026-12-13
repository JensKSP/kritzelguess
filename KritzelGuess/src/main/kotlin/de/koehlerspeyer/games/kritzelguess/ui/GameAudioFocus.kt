/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.os.Handler
import android.os.Looper
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

internal interface AudioFocusOwner {
    val isPaused: Boolean

    fun acquire(): Boolean

    fun end()

    fun beginForeground()
}

internal enum class FocusChange {
    PAUSED,
    RESUMED,
    LOST,
}

/**
 * Background music plays only while the game holds audio focus, so starting it pauses other apps' music as Android
 * expects. When another app takes focus for good, the game yields until the next foreground cycle. Idle cleanup and
 * in-game pauses release focus without clearing that decision. Android ducks short notifications by itself.
 */
internal class GameAudioFocus(context: Context, attributes: AudioAttributes, onChange: (FocusChange) -> Unit) :
    AudioFocusOwner {
    private var isHeld = false
    private var isYielded = false

    /**
     * A call or another short focus request has paused the loop; it continues when focus returns. Compose follows it,
     * so a badge ceremony waits for the interruption to end.
     */
    override var isPaused by mutableStateOf(false)
        private set

    private val audio = context.getSystemService(AudioManager::class.java)
    private val request =
        AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
            .setAudioAttributes(attributes)
            .setOnAudioFocusChangeListener(
                { change -> onFocusChange(change, onChange) },
                Handler(Looper.getMainLooper()),
            )
            .build()

    /** Returns whether a loop may play. */
    override fun acquire(): Boolean {
        if (!isHeld && !isYielded) {
            isHeld = audio.requestAudioFocus(request) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
        }
        return isHeld
    }

    /** Gives focus back without overriding another app's permanent interruption. */
    override fun end() = release()

    /** Only returning from the background starts a new opportunity to acquire focus. */
    override fun beginForeground() {
        isYielded = false
    }

    private fun onFocusChange(change: Int, onChange: (FocusChange) -> Unit) {
        if (!isHeld) return
        when (change) {
            AudioManager.AUDIOFOCUS_GAIN -> {
                isPaused = false
                onChange(FocusChange.RESUMED)
            }
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT -> {
                isPaused = true
                onChange(FocusChange.PAUSED)
            }
            AudioManager.AUDIOFOCUS_LOSS -> {
                // Android has already removed this request from the focus stack.
                isHeld = false
                isPaused = false
                isYielded = true
                onChange(FocusChange.LOST)
            }
        }
    }

    private fun release() {
        if (isHeld) audio.abandonAudioFocusRequest(request)
        isHeld = false
        isPaused = false
    }
}
