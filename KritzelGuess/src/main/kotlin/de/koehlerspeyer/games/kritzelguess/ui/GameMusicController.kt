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
import de.koehlerspeyer.games.kritzelguess.game.GameState
import de.koehlerspeyer.games.kritzelguess.game.RoundOutcome
import de.koehlerspeyer.games.kritzelguess.game.multiplayer.MultiplayerMatchPhase
import de.koehlerspeyer.games.kritzelguess.game.multiplayer.MultiplayerMatchState

private const val AMBIENT_VOLUME = .32f
private const val EVENT_VOLUME = .58f

/**
 * Owns one background loop and one round-result cue. All calls are made on main.
 *
 * Loops play only while the game holds audio focus. If another app takes focus for good, the game stays quiet until it
 * is paused, for example by leaving the app. Short cues still play.
 */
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
    private val focus =
        GameAudioFocus(appContext, attributes) { change ->
            when (change) {
                FocusChange.PAUSED -> loop?.takeIf { it.isPlaying }?.pause()
                FocusChange.RESUMED -> loop?.takeUnless { it.isPlaying }?.start()
                FocusChange.LOST -> stopLoop()
            }
        }
    private var resumeAt: Pair<Int, Int>? = null

    // Where the loop stands, so a paused game continues it instead of starting the track again.
    private val loopPosition: Pair<Int, Int>?
        get() {
            val resource = loopResource ?: return null
            return loop?.let { resource to it.currentPosition }
        }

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

    fun update(
        state: GameState,
        enabled: Boolean,
        isLoopAllowed: Boolean = true,
        sharedRound: MultiplayerMatchState? = null,
    ) {
        claimExclusiveOwnership()
        val resultMarker = "${state.sessionId}:${state.roundResults.size}"
        val hasNewResult = state.roundResults.isNotEmpty() && resultMarker != observedResult

        val isPaused = state.isPaused || sharedRound?.isPaused == true
        if (!enabled || isPaused) {
            // Muting consumes existing results; a reconnect pause defers a new cue until resume.
            if (!enabled) observedResult = resultMarker
            loopPosition?.let { resumeAt = it }
            stopAll()
            return
        }
        observedResult = resultMarker
        val desiredLoop =
            gameMusicTrack(state = state, isLoopAllowed = isLoopAllowed, sharedRound = sharedRound)?.resourceId
        if (state.route == AppRoute.Game && hasNewResult) {
            if (sharedRound?.phase == MultiplayerMatchPhase.DRAWING && desiredLoop != null) {
                playLoop(desiredLoop)
            } else {
                stopLoop()
            }
            playCue(state.roundResults.last().outcome.cueResource)
            return
        }
        // A shared loop can coexist with a local cue; changing shared phase must not truncate that cue.
        if (desiredLoop == null) stopLoop() else playLoop(desiredLoop)
    }

    private fun playLoop(@RawRes resource: Int) {
        if (loopResource == resource && loop != null) return
        if (!focus.acquire()) {
            stopLoop()
            return
        }
        val position = resumeAt?.takeIf { it.first == resource }?.second
        resumeAt = null
        stopCue()
        stopLoop()
        loop =
            create(resource).also { player ->
                loopResource = resource
                player.isLooping = true
                player.setVolume(AMBIENT_VOLUME, AMBIENT_VOLUME)
                if (position != null) player.seekTo(position)
                if (!focus.isPaused) player.start()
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
        focus.end()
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

private val GameMusicTrack.resourceId: Int
    get() =
        when (this) {
            GameMusicTrack.MENU -> R.raw.menu_music
            GameMusicTrack.GAMEPLAY -> R.raw.gameplay_music
        }

private val RoundOutcome.cueResource: Int
    get() = if (this == RoundOutcome.RECOGNIZED) R.raw.round_success else R.raw.round_failure
