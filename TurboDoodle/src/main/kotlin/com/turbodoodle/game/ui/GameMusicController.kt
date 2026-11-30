/*
 * Copyright (c) 2026 Jens Köhler <jens+turbodoodle@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package com.turbodoodle.game.ui

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import androidx.annotation.RawRes
import com.turbodoodle.game.R
import com.turbodoodle.game.game.AppRoute
import com.turbodoodle.game.game.GamePhase
import com.turbodoodle.game.game.GameState
import com.turbodoodle.game.game.RoundOutcome

/** Owns one background loop and one round-result cue. All calls are made on main. */
internal class GameMusicController(context: Context) : AutoCloseable {
    companion object {
        private val ownershipLock = Any()
        private var activeController: GameMusicController? = null
    }

    private val appContext = context.applicationContext
    private val attributes =
        AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_GAME)
            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
            .build()
    private var loop: MediaPlayer? = null
    private var loopResource: Int? = null
    private var cue: MediaPlayer? = null
    private var observedResult = ""

    fun update(state: GameState, enabled: Boolean) {
        claimExclusiveOwnership()
        val resultMarker = "${state.sessionId}:${state.roundResults.size}"
        val hasNewResult = state.roundResults.isNotEmpty() && resultMarker != observedResult
        observedResult = resultMarker

        if (!enabled || state.paused) {
            stopAll()
            return
        }
        if (state.route == AppRoute.Game && hasNewResult) {
            stopLoop()
            playCue(
                if (state.roundResults.last().outcome == RoundOutcome.RECOGNIZED) R.raw.round_success
                else R.raw.round_failure,
            )
            return
        }
        val desiredLoop =
            when {
                state.route != AppRoute.Game -> R.raw.menu_music
                state.phase == GamePhase.WaitingToDraw || state.phase == GamePhase.Drawing -> R.raw.gameplay_music
                else -> null
            }
        if (desiredLoop == null) stopLoop() else playLoop(desiredLoop)
    }

    private fun playLoop(@RawRes resource: Int) {
        stopCue()
        if (loopResource == resource && loop != null) return
        stopLoop()
        loop =
            create(resource).also {
                loopResource = resource
                it.isLooping = true
                it.setVolume(0.32f, 0.32f)
                it.start()
            }
    }

    private fun playCue(@RawRes resource: Int) {
        stopCue()
        cue =
            create(resource).also { player ->
                player.setVolume(0.58f, 0.58f)
                player.setOnCompletionListener {
                    it.release()
                    if (cue === it) cue = null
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
                    if (cue === failed) cue = null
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

    private fun MediaPlayer.stopAndRelease() {
        setOnCompletionListener(null)
        setOnErrorListener(null)
        runCatching { if (isPlaying) stop() }
        release()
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
}
