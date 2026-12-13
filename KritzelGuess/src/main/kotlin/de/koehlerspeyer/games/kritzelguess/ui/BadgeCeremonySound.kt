/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.MediaPlayer
import de.koehlerspeyer.games.kritzelguess.R
import de.koehlerspeyer.games.kritzelguess.game.CeremonyCue

// As loud as the round-result cues.
private const val CEREMONY_VOLUME = .58f

/**
 * Plays the ceremony's two cues. Like the result cues they are game sounds: the Music switch does not mute them, the
 * device volume controls them, and they never request audio focus. They stay quiet during calls. Both are prepared when
 * the ceremony opens, so each starts on time. All calls are made on main.
 */
internal class BadgeCeremonySound(context: Context) : AutoCloseable {
    private val appContext = context.applicationContext
    private val audio = appContext.getSystemService(AudioManager::class.java)
    private val attributes =
        AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_GAME)
            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
            .build()
    private val players = mutableMapOf<CeremonyCue, MediaPlayer>()
    private val modeListener = AudioManager.OnModeChangedListener { mode ->
        if (mode != AudioManager.MODE_NORMAL) stop()
    }

    /** The cues started so far, newest last, for tests. */
    val started = mutableListOf<CeremonyCue>()

    init {
        audio.addOnModeChangedListener(appContext.mainExecutor, modeListener)
    }

    /** Opens the cues that [cues] need ahead of time; a cue that cannot open stays silent. */
    fun prepare(cues: Collection<CeremonyCue>) {
        cues
            .filterNot { it in players }
            .forEach { cue ->
                MediaPlayer.create(appContext, cue.resource, attributes, 0)?.let { player ->
                    player.setVolume(CEREMONY_VOLUME, CEREMONY_VOLUME)
                    player.setOnErrorListener { failed, _, _ ->
                        players.remove(cue)
                        failed.release()
                        true
                    }
                    players[cue] = player
                }
            }
    }

    /**
     * Starts [cue] [offsetMs] into it, where the animation already is after a late frame, and ends any other; not while
     * a call is ringing or active, and not once the cue would be over.
     */
    fun play(cue: CeremonyCue, offsetMs: Long = 0) {
        stop()
        val offset = offsetMs.coerceAtLeast(0)
        val player = players[cue]?.takeIf { audio.mode == AudioManager.MODE_NORMAL && offset < it.duration } ?: return
        player.seekTo(offset.toInt())
        player.start()
        started += cue
    }

    fun stop() {
        players.values.forEach { player -> runCatching { if (player.isPlaying) player.pause() } }
    }

    override fun close() {
        audio.removeOnModeChangedListener(modeListener)
        players.values.forEach { it.release() }
        players.clear()
    }
}

private val CeremonyCue.resource: Int
    get() =
        when (this) {
            CeremonyCue.FULL -> R.raw.badge_ceremony
            CeremonyCue.HIT -> R.raw.badge_hit
        }
