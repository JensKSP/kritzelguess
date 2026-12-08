/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import androidx.annotation.RawRes
import de.koehlerspeyer.games.kritzelguess.R
import de.koehlerspeyer.games.kritzelguess.game.AppRoute
import de.koehlerspeyer.games.kritzelguess.game.GamePhase
import de.koehlerspeyer.games.kritzelguess.game.GameState
import de.koehlerspeyer.games.kritzelguess.game.RoundOutcome

private const val AMBIENT_VOLUME = .32f
private const val EVENT_VOLUME = .58f

/** Owns one background loop and one round-result cue. All calls are made on main. */
internal class GameMusicController(context: Context) : AutoCloseable {
    private val appContext = context.applicationContext
    private val attributes =
        AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_GAME)
            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
            .build()
    private var loop: MediaPlayer? = null
    private var loopResource: Int? = null
    private var cue: MediaPlayer? = null
    private var cueResource: Int? = null
    private var observedResult = ""
    private var observedDefeat = ""
    private var cueStarts = 0L

    internal val currentLoopResource: Int?
        get() = loopResource

    internal val currentCueResource: Int?
        get() = cueResource

    internal val cueStartCount: Long
        get() = cueStarts

    fun announceConnectionDefeat(key: String, enabled: Boolean) {
        if (key == observedDefeat) return
        observedDefeat = key
        if (!enabled) return
        claimExclusiveOwnership()
        stopLoop()
        playCue(R.raw.round_failure)
    }

    fun update(state: GameState, enabled: Boolean, isLoopAllowed: Boolean = true) {
        claimExclusiveOwnership()
        val resultMarker = "${state.sessionId}:${state.roundResults.size}"
        val hasNewResult = state.roundResults.isNotEmpty() && resultMarker != observedResult
        observedResult = resultMarker

        if (!enabled || state.isPaused) {
            stopAll()
            return
        }
        if (state.route == AppRoute.Game && hasNewResult) {
            stopLoop()
            playCue(
                if (state.roundResults.last().outcome == RoundOutcome.RECOGNIZED) {
                    R.raw.round_success
                } else {
                    R.raw.round_failure
                },
            )
            return
        }
        // Guest loop suppression must never stop or suppress that device's result cue.
        val desiredLoop =
            when {
                !isLoopAllowed -> null
                state.route != AppRoute.Game || state.phase == GamePhase.WaitingToDraw -> R.raw.menu_music
                state.phase == GamePhase.Drawing -> R.raw.gameplay_music
                else -> null
            }
        if (desiredLoop == null) stopLoop() else playLoop(desiredLoop)
    }

    private fun playLoop(@RawRes resource: Int) {
        stopCue()
        if (loopResource == resource && loop != null) return
        stopLoop()
        loop =
            create(resource).also { player ->
                loopResource = resource
                player.isLooping = true
                player.setVolume(AMBIENT_VOLUME, AMBIENT_VOLUME)
                player.start()
            }
    }

    private fun playCue(@RawRes resource: Int) {
        stopCue()
        cue =
            create(resource).also { player ->
                cueResource = resource
                cueStarts++
                player.setVolume(EVENT_VOLUME, EVENT_VOLUME)
                player.setOnCompletionListener { completed ->
                    completed.release()
                    if (cue === completed) {
                        cue = null
                        cueResource = null
                    }
                }
                player.start()
            }
    }

    private fun create(@RawRes resource: Int): MediaPlayer =
        requireNotNull(MediaPlayer.create(appContext, resource, attributes, 0)) {
                "Unable to open music resource $resource"
            }
            .also { player ->
                player.setOnErrorListener { failed, _, _ ->
                    failed.release()
                    if (loop === failed) {
                        loop = null
                        loopResource = null
                    }
                    if (cue === failed) {
                        cue = null
                        cueResource = null
                    }
                    true
                }
            }

    private fun stopLoop() {
        loop?.stopAndRelease()
        loop = null
        loopResource = null
    }

    private fun stopCue() {
        cue?.stopAndRelease()
        cue = null
        cueResource = null
    }

    private fun stopAll() {
        stopLoop()
        stopCue()
    }

    private fun claimExclusiveOwnership() =
        synchronized(ownershipLock) {
            if (activeController !== this) {
                activeController?.stopAll()
                activeController = this
            }
        }

    override fun close() =
        synchronized(ownershipLock) {
            // An Activity recreation can dispose the old composition after the new
            // controller has started. The old owner must never stop the new music.
            if (activeController === this) {
                stopAll()
                activeController = null
            } else {
                stopAll()
            }
        }

    companion object {
        private val ownershipLock = Any()
        private var activeController: GameMusicController? = null
    }
}

private fun MediaPlayer.stopAndRelease() {
    setOnCompletionListener(null)
    setOnErrorListener(null)
    runCatching { if (isPlaying) stop() }
    release()
}
