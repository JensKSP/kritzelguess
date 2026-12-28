/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui

import android.media.MediaPlayer
import androidx.annotation.RawRes
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

private const val EVENT_VOLUME = .58f
private const val DUCKED_VOLUME = .2f

/** Plays one cue at a time, as for the result of a round, with players that [open] prepares. Called on main. */
internal class CuePlayer(private val open: (Int) -> MediaPlayer) {
    private var player: MediaPlayer? = null
    private var isUnderVoice = false
    private var isDucked = false

    /** Compose follows it, so a badge ceremony can wait until the cue has ended. */
    var resource: Int? by mutableStateOf(null)
        private set

    var startCount = 0L
        private set

    val isPlaying: Boolean
        get() = player != null

    private val volume
        get() = if (isUnderVoice && isDucked) DUCKED_VOLUME else EVENT_VOLUME

    /**
     * Calls [onEnd] when the cue is over, but not when another one or [stop] ends it. With [isUnderVoice], it dips
     * while something is read aloud.
     */
    fun play(@RawRes next: Int, isUnderVoice: Boolean, onEnd: () -> Unit) {
        stop()
        this.isUnderVoice = isUnderVoice
        val started = open(next)
        val end = {
            started.release()
            if (player === started) {
                player = null
                resource = null
                onEnd()
            }
        }
        player = started
        resource = next
        startCount++
        started.setVolume(volume, volume)
        started.setOnCompletionListener { end() }
        started.setOnErrorListener { _, _, _ ->
            end()
            true
        }
        started.start()
    }

    fun stop() {
        player?.stopAndRelease()
        player = null
        resource = null
    }

    fun duck(isDucked: Boolean) {
        this.isDucked = isDucked
        // The player may have failed and been released by its error listener.
        runCatching { player?.setVolume(volume, volume) }
    }
}
