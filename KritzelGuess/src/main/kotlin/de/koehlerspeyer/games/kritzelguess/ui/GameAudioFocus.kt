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

internal interface GameAudioFocus {
    fun request(): Boolean

    fun abandon()

    fun resetInterruption() = abandon()
}

/** Android owns interruptions; the game resumes only its loop when transient focus returns. */
internal class AndroidGameAudioFocus(
    context: Context,
    attributes: AudioAttributes,
    onChanged: (Boolean) -> Unit,
) : GameAudioFocus {
    private val manager = context.getSystemService(AudioManager::class.java)
    private var isRequested = false
    private var isGranted = false
    private var isYielded = false
    private val focus =
        AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
            .setAudioAttributes(attributes)
            .setWillPauseWhenDucked(true)
            .setOnAudioFocusChangeListener(
                { change ->
                    if (isRequested) {
                        isGranted = change == AudioManager.AUDIOFOCUS_GAIN
                        if (change == AudioManager.AUDIOFOCUS_LOSS) {
                            isRequested = false
                            isYielded = true
                        }
                        onChanged(isGranted)
                    }
                },
                Handler(Looper.getMainLooper()),
            )
            .build()

    override fun request(): Boolean {
        if (!isRequested && !isYielded) {
            isGranted = manager.requestAudioFocus(focus) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
            isRequested = isGranted
        }
        return isGranted
    }

    override fun resetInterruption() {
        isYielded = false
    }

    override fun abandon() {
        if (isRequested) manager.abandonAudioFocusRequest(focus)
        isRequested = false
        isGranted = false
    }
}
