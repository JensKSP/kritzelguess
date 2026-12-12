/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui

import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool
import de.koehlerspeyer.games.kritzelguess.R

private const val TICK_VOLUME = .5f
private const val TICK_PRIORITY = 1
private const val NORMAL_RATE = 1f
private const val MINOR_THIRD_UP_RATE = 1.189f

/**
 * Plays the countdown tick with low latency from memory. It has one stream, so a tick ends the one before it. The last
 * ticks play a minor third higher, which sounds more urgent without changing the tick's character. The caller decides
 * whether a game sound may play at all.
 */
internal class CountdownTickPlayer(context: Context) : AutoCloseable {
    private val pool =
        SoundPool.Builder()
            .setMaxStreams(1)
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_GAME)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build(),
            )
            .build()
    private val sound = pool.load(context, R.raw.countdown_tick, 1)
    private var stream = 0

    /** Loading takes a moment after creation; a tick before then stays silent. */
    var isReady = false
        private set

    init {
        // The pool reports on this thread's looper, so the listener is in place before the load can complete.
        pool.setOnLoadCompleteListener { _, loaded, status -> if (loaded == sound && status == 0) isReady = true }
    }

    /** Returns whether the tick started. */
    fun play(isHigh: Boolean): Boolean {
        if (!isReady) return false
        stop()
        val rate = if (isHigh) MINOR_THIRD_UP_RATE else NORMAL_RATE
        stream = pool.play(sound, TICK_VOLUME, TICK_VOLUME, TICK_PRIORITY, 0, rate)
        return stream != 0
    }

    fun stop() {
        if (stream != 0) pool.stop(stream)
        stream = 0
    }

    override fun close() {
        stop()
        pool.release()
    }
}
