/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui

import android.animation.ValueAnimator
import android.media.AudioAttributes
import android.media.MediaPlayer

private const val AMBIENT_VOLUME = .32f
private const val DUCKED_SHARE = .3f
private const val DIP_MS = 250L
private const val RISE_MS = 600L

/**
 * The background loop's level. While the prompt is read aloud, the loop dips under the voice and then rises again, the
 * way a radio host's music does. A loop that starts during the dip starts low. Called on main.
 */
internal class LoopVolume {
    private var player: MediaPlayer? = null
    private var fade: ValueAnimator? = null
    private var isDucked = false

    var level = AMBIENT_VOLUME
        private set

    fun attach(started: MediaPlayer) {
        detach()
        player = started
        level = target()
        started.setVolume(level, level)
    }

    fun detach() {
        fade?.cancel()
        fade = null
        player = null
    }

    fun duck(ducked: Boolean) {
        if (isDucked == ducked) return
        isDucked = ducked
        fade?.cancel()
        val playing = player
        if (playing == null) {
            level = target()
            return
        }
        // With animations turned off in the system settings the level changes at once.
        fade =
            ValueAnimator.ofFloat(level, target()).apply {
                duration = if (ducked) DIP_MS else RISE_MS
                addUpdateListener { animation ->
                    level = animation.animatedValue as Float
                    // The player may have failed and been released by its error listener.
                    runCatching { playing.setVolume(level, level) }
                }
                start()
            }
    }

    private fun target() = if (isDucked) AMBIENT_VOLUME * DUCKED_SHARE else AMBIENT_VOLUME
}

internal fun MediaPlayer.stopAndRelease() {
    setOnCompletionListener(null)
    setOnErrorListener(null)
    runCatching { if (isPlaying) stop() }
    release()
}

internal fun gameAudioAttributes(): AudioAttributes =
    AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_GAME)
        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
        .build()
