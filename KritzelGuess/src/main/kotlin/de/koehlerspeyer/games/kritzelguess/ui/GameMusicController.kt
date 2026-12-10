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
import android.media.ToneGenerator
import android.os.Handler
import android.os.Looper
import androidx.annotation.RawRes
import de.koehlerspeyer.games.kritzelguess.R
import de.koehlerspeyer.games.kritzelguess.game.AppRoute
import de.koehlerspeyer.games.kritzelguess.game.GameState
import de.koehlerspeyer.games.kritzelguess.game.RoundOutcome
import de.koehlerspeyer.games.kritzelguess.game.multiplayer.MultiplayerMatchPhase
import de.koehlerspeyer.games.kritzelguess.game.multiplayer.MultiplayerMatchState

private const val AMBIENT_VOLUME = .32f
private const val EVENT_VOLUME = .58f
private const val WRONG_GUESS_VOLUME = 80
private const val WRONG_GUESS_DURATION_MS = 140

/** Owns one background loop and one round-result cue. All calls are made on main. */
@Suppress("TooManyFunctions") // Playback, focus and lifecycle share one audio owner.
internal class GameMusicController(
    context: Context,
    focusFactory: ((FocusChange) -> Unit) -> AudioFocusOwner = { changed ->
        GameAudioFocus(context.applicationContext, gameAudioAttributes(), changed)
    },
) : AutoCloseable {
    private val appContext = context.applicationContext
    private val attributes = gameAudioAttributes()
    private var isForeground = true
    private var isClosed = false
    private var desiredLoop: Int? = null
    private var lastRequest: MusicRequest? = null
    private var tone: ToneGenerator? = null
    private var loop: MediaPlayer? = null
    private var loopResource: Int? = null
    private var cue: MediaPlayer? = null
    private var cueResource: Int? = null
    private var observedResult = ""
    private var observedDefeat = ""
    private var cueStarts = 0L

    private val focus = focusFactory(::focusChanged)
    private var resumeAt: Pair<Int, Int>? = null

    private val loopPosition: Pair<Int, Int>?
        get() {
            val resource = loopResource ?: return null
            return loop?.let { resource to it.currentPosition }
        }

    internal val currentLoopResource: Int?
        get() = loopResource

    internal val currentLoopPositionMs: Int?
        get() = loop?.currentPosition

    internal val isLoopPlaying: Boolean
        get() = loop?.isPlaying == true

    internal val currentCueResource: Int?
        get() = cueResource

    internal val cueStartCount: Long
        get() = cueStarts

    private fun focusChanged(change: FocusChange) {
        if (change == FocusChange.RESUMED && isForeground && !isClosed) {
            desiredLoop?.let(::playLoop)
        } else {
            loopPosition?.let { resumeAt = it }
            stopAll(releaseFocus = false)
        }
    }

    fun announceConnectionDefeat(key: String, enabled: Boolean) {
        if (key == observedDefeat) return
        observedDefeat = key
        if (!enabled || !isForeground) return
        claimExclusiveOwnership()
        desiredLoop = null
        stopLoop()
        playCue(R.raw.round_failure)
    }

    fun update(
        state: GameState,
        enabled: Boolean,
        isLoopAllowed: Boolean = true,
        sharedRound: MultiplayerMatchState? = null,
    ) {
        lastRequest =
            MusicRequest(state = state, isEnabled = enabled, isLoopAllowed = isLoopAllowed, sharedRound = sharedRound)
        claimExclusiveOwnership()
        val resultMarker = "${state.sessionId}:${state.roundResults.size}"
        val hasNewResult = state.roundResults.isNotEmpty() && resultMarker != observedResult

        val isPaused = state.isPaused || sharedRound?.isPaused == true
        if (!enabled || isPaused || !isForeground) {
            desiredLoop = null
            // Muting consumes existing results; a reconnect pause defers a new cue until resume.
            if (!enabled || !isForeground) observedResult = resultMarker
            loopPosition?.let { resumeAt = it }
            stopAll()
            return
        }
        observedResult = resultMarker
        val requestedLoop =
            gameMusicTrack(state = state, isLoopAllowed = isLoopAllowed, sharedRound = sharedRound)?.resourceId
        desiredLoop = requestedLoop
        if (state.route == AppRoute.Game && hasNewResult) {
            if (sharedRound?.phase == MultiplayerMatchPhase.DRAWING && requestedLoop != null) {
                playLoop(requestedLoop)
            } else {
                stopLoop()
            }
            playCue(state.roundResults.last().outcome.cueResource)
            return
        }
        // A shared loop can coexist with a local cue; changing shared phase must not truncate that cue.
        if (requestedLoop == null) {
            stopLoop()
            releaseIdleFocus()
        } else {
            playLoop(requestedLoop)
        }
    }

    /** Visibility is independent of the shared network clock and stops audio immediately on pause. */
    fun setForeground(foreground: Boolean) {
        if (isForeground == foreground) return
        isForeground = foreground
        if (!foreground) {
            desiredLoop = null
            loopPosition?.let { resumeAt = it }
            stopAll()
        } else {
            focus.beginForeground()
            lastRequest?.let { request ->
                update(
                    state = request.state,
                    enabled = request.isEnabled,
                    isLoopAllowed = request.isLoopAllowed,
                    sharedRound = request.sharedRound,
                )
            }
        }
    }

    fun wrongGuess() {
        if (isClosed || !isForeground || lastRequest?.isEnabled != true) return
        if (!focus.acquire() || focus.isPaused) return
        val player = tone ?: ToneGenerator(AudioManager.STREAM_MUSIC, WRONG_GUESS_VOLUME).also { tone = it }
        player.startTone(ToneGenerator.TONE_PROP_BEEP, WRONG_GUESS_DURATION_MS)
        Handler(Looper.getMainLooper()).postDelayed({ releaseIdleFocus() }, WRONG_GUESS_DURATION_MS.toLong())
    }

    private fun acquirePlaybackFocus(): Boolean {
        if (isClosed || !isForeground) return false
        return focus.acquire() && !focus.isPaused
    }

    private fun playLoop(@RawRes resource: Int) {
        if (!acquirePlaybackFocus()) return
        if (loopResource == resource && loop != null) return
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
                player.start()
            }
    }

    private fun playCue(@RawRes resource: Int) {
        if (!acquirePlaybackFocus()) return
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
                        releaseIdleFocus()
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

    private fun releaseIdleFocus() {
        if (loop == null && cue == null && !focus.isPaused) focus.end()
    }

    private fun stopAll(releaseFocus: Boolean = true) {
        stopLoop()
        stopCue()
        tone?.release()
        tone = null
        if (releaseFocus) focus.end()
    }

    private fun claimExclusiveOwnership() =
        synchronized(ownershipLock) {
            if (activeController !== this) {
                activeController?.desiredLoop = null
                activeController?.stopAll()
                activeController = this
            }
        }

    override fun close() =
        synchronized(ownershipLock) {
            isClosed = true
            desiredLoop = null
            lastRequest = null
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

private data class MusicRequest(
    val state: GameState,
    val isEnabled: Boolean,
    val isLoopAllowed: Boolean,
    val sharedRound: MultiplayerMatchState?,
)

private fun gameAudioAttributes(): AudioAttributes =
    AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_GAME)
        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
        .build()
