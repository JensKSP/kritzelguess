/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui

import android.content.Context
import android.media.AudioManager
import android.media.MediaPlayer
import android.media.ToneGenerator
import android.os.SystemClock
import androidx.annotation.RawRes
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import de.koehlerspeyer.games.kritzelguess.R
import de.koehlerspeyer.games.kritzelguess.game.AppRoute
import de.koehlerspeyer.games.kritzelguess.game.GamePhase
import de.koehlerspeyer.games.kritzelguess.game.GameState
import de.koehlerspeyer.games.kritzelguess.game.RoundOutcome
import de.koehlerspeyer.games.kritzelguess.game.multiplayer.MultiplayerMatchPhase
import de.koehlerspeyer.games.kritzelguess.game.multiplayer.MultiplayerMatchState

private const val WRONG_GUESS_VOLUME = 80
private const val WRONG_GUESS_DURATION_MS = 140

/**
 * Owns one background loop, one round-result cue, the wrong-guess beep and the countdown tick. All calls are made on
 * main.
 *
 * The music setting mutes only the loops, so the gameplay loop's faster tempo near the deadline needs music on. Cues,
 * the beep and the ticks are game sounds that the device volume controls. They use the audio focus a loop already holds
 * but never request it, so other apps' music keeps playing. They stay quiet in the background, during calls and while a
 * transient interruption has paused the game's music.
 */
@Suppress("TooManyFunctions") // Playback, focus and lifecycle share one audio owner.
internal class GameMusicController(
    context: Context,
    focusFactory: ((FocusChange) -> Unit) -> AudioFocusOwner = { changed ->
        GameAudioFocus(context.applicationContext, gameAudioAttributes(), changed)
    },
) : AutoCloseable {
    private val appContext = context.applicationContext
    private val attributes = gameAudioAttributes()
    private val audio = appContext.getSystemService(AudioManager::class.java)
    // Compose follows it, so a badge ceremony waits for the call to end. Some calls take no audio focus.
    private var isInCall by mutableStateOf(audio.mode != AudioManager.MODE_NORMAL)
    private var isForeground = true
    private var isBound = false
    private var isClosed = false
    private var desiredLoop: Int? = null
    private var sceneLoop: Int? = null
    private var journeyLoop: Int? = null
    private var cueRound: Pair<String, Int>? = null
    private var lastRequest: MusicRequest? = null
    private var tone: ToneGenerator? = null
    private var loop: MediaPlayer? = null
    private var loopResource: Int? = null
    private val cue = CuePlayer(::create)
    private var isDefeatCue = false
    private var isJourneyCue = false
    private var isLoopHeld = false
    private var observedResult = ""
    private var watchedSession: Long? = null
    private var backgroundMarker: String? = null
    private var observedDefeat = ""
    private var wrongGuessStarts = 0L
    private val ticks = CountdownTickPlayer(appContext)
    private var tickStarts = 0L
    private var beepEndsAtMs = 0L
    private var isRushed = false
    private val loopVolume = LoopVolume()

    private val focus = focusFactory(::focusChanged)
    private var resumeAt: Pair<Int, Int>? = null
    private val modeListener = AudioManager.OnModeChangedListener(::audioModeChanged)

    init {
        audio.addOnModeChangedListener(appContext.mainExecutor, modeListener)
    }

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
        get() = cue.resource

    /** A call rings or runs, or another app has paused the game's sounds for a moment, as for an announcement. */
    internal val isInterrupted: Boolean
        get() = isInCall || focus.isPaused

    internal val cueStartCount: Long
        get() = cue.startCount

    internal val wrongGuessStartCount: Long
        get() = wrongGuessStarts

    internal val tickStartCount: Long
        get() = tickStarts

    internal val isTickReady: Boolean
        get() = ticks.isReady

    internal val currentLoopVolume: Float?
        get() = loop?.let { loopVolume.level }

    internal val currentLoopSpeed: Float?
        get() = loop?.let { player -> runCatching { player.playbackParams.speed }.getOrNull() }

    private fun focusChanged(change: FocusChange) {
        if (change == FocusChange.RESUMED && isForeground && !isClosed) {
            // Music may have been muted during the interruption; then nothing needs the returned focus.
            val resource = desiredLoop
            when {
                resource == null -> releaseIdleFocus()
                !isLoopHeld -> playLoop(resource)
            }
        } else {
            loopPosition?.let { resumeAt = it }
            stopAll(releaseFocus = false)
        }
    }

    private fun audioModeChanged(mode: Int) {
        isInCall = mode != AudioManager.MODE_NORMAL
        // Game sounds hold no focus of their own, so a call that starts while they play stops them here.
        if (mode == AudioManager.MODE_NORMAL) return
        stopCue()
        tone?.stopTone()
        ticks.stop()
        releaseIdleFocus()
    }

    fun announceConnectionDefeat(key: String) {
        if (key == observedDefeat) return
        observedDefeat = key
        if (!isForeground) return
        claimExclusiveOwnership()
        desiredLoop = null
        stopLoop()
        playCue(R.raw.round_failure)
        isDefeatCue = cue.isPlaying
    }

    fun update(
        state: GameState,
        enabled: Boolean,
        isLoopAllowed: Boolean = true,
        sharedRound: MultiplayerMatchState? = null,
        isDefeated: Boolean = false,
    ) {
        val request =
            MusicRequest(
                state = state,
                isEnabled = enabled,
                isLoopAllowed = isLoopAllowed,
                sharedRound = sharedRound,
                isDefeated = isDefeated,
            )
        apply(request = request, isReplay = false)
    }

    /** The loop dips while the prompt is read aloud and rises again afterwards. So does the journey's cue. */
    fun duckLoop(ducked: Boolean) {
        loopVolume.duck(ducked)
        cue.duck(ducked)
    }

    /** Near its round's deadline the gameplay loop plays faster, now and whenever it starts again, as after a pause. */
    fun setRushed(rushed: Boolean) {
        if (isRushed == rushed) return
        isRushed = rushed
        syncLoopSpeed()
    }

    /** A place of the picture journey has its own loop, heard while the journey is open. Null is the menu's again. */
    fun setJourneyLoop(@RawRes resource: Int?) {
        if (journeyLoop == resource) return
        journeyLoop = resource
        if (isClosed || !isActiveOwner()) return
        lastRequest?.let { request -> apply(request = request, isReplay = true) }
    }

    /**
     * The journey announces a recognized drawing or the end of the time with the same cue as the games. The place's
     * loop waits until the cue has ended or the player goes on, which [outcome] null says.
     */
    fun announceJourneyResult(outcome: RoundOutcome?) {
        if (isClosed || !isActiveOwner()) return
        if (outcome == null && !isJourneyCue) return
        stopCue()
        if (outcome != null) {
            holdCurrentLoop()
            playCue(outcome.cueResource, isUnderVoice = true)
            isJourneyCue = cue.isPlaying
        }
        lastRequest?.let { request -> apply(request = request, isReplay = true) }
    }

    private fun apply(request: MusicRequest, isReplay: Boolean) {
        lastRequest = request
        claimExclusiveOwnership()
        val state = request.state
        val sharedRound = request.sharedRound
        // A tick belongs to this device's running drawing; a result, a pause or leaving the round ends it at once.
        if (state.route != AppRoute.Game || state.phase != GamePhase.Drawing) ticks.stop()
        val isPaused = request.isHeldBack()
        // A replay on return carries the state from before leaving, so a pending result waits for a fresh update.
        val hasNewResult = takeNewResult(request = request, isDeferred = isPaused || isReplay)
        // The defeat screen keeps its cue while the abandoned match behind it is paused.
        if (!isForeground || isPaused && !request.isDefeated) {
            desiredLoop = null
            loopPosition?.let { resumeAt = it }
            stopAll()
            return
        }
        val requestedLoop = loopFor(request)
        desiredLoop = requestedLoop
        if (state.route == AppRoute.Game && hasNewResult) {
            if (sharedRound?.phase == MultiplayerMatchPhase.DRAWING && requestedLoop != null) {
                playLoop(requestedLoop)
            } else {
                stopLoop()
            }
            playCue(state.roundResults.last().outcome.cueResource)
            cueRound = sharedRound?.roundKey
            return
        }
        // A shared loop can coexist with a local cue; changing shared phase must not truncate that cue.
        followLoop(requestedLoop)
    }

    private fun followLoop(@RawRes resource: Int?) {
        if (resource == null) {
            stopLoop()
            releaseIdleFocus()
        } else if (isLoopHeld || isJourneyCue) {
            holdCurrentLoop()
        } else {
            playLoop(resource)
        }
    }

    /**
     * A badge ceremony holds the loop: it stops but keeps the game's audio focus, so interruptions still reach the
     * game, and continues where it stopped once released. Where no loop plays, nothing asks for focus.
     */
    fun holdLoop(isHeld: Boolean) {
        if (isHeld == isLoopHeld) return
        isLoopHeld = isHeld
        // An old screen's ceremony can end after a recreated screen's controller has taken over; it leaves that music.
        if (isClosed || !isActiveOwner()) return
        lastRequest?.let { request -> apply(request = request, isReplay = true) }
    }

    private fun isActiveOwner(): Boolean = synchronized(ownershipLock) { activeController === this }

    private fun holdCurrentLoop() {
        loopPosition?.let { resumeAt = it }
        stopLoop()
    }

    // A cue plays only for a result that arrived while this controller watched its session in the foreground, and
    // only while that round's result shows.
    private fun takeNewResult(request: MusicRequest, isDeferred: Boolean): Boolean {
        val state = request.state
        val marker = state.resultMarker
        val isWatched =
            state.sessionId == watchedSession && state.isResultOfRound(request.sharedRound) && !request.isDefeated
        watchedSession = state.sessionId
        val isNew = isWatched && state.isTerminal && state.roundResults.isNotEmpty() && marker != observedResult
        when {
            // A session first seen here, as after a restore or an Activity recreation, brings no new results. Nor
            // does a network result once the shared match has moved on to another round or ended in a defeat.
            !isWatched -> observedResult = marker
            // Results that arrive in the background stay quiet; one deferred before leaving stays pending.
            !isForeground -> if (marker != backgroundMarker) observedResult = marker
            // A pause, local or for a reconnect, defers a new cue until the round resumes.
            isDeferred -> Unit
            else -> observedResult = marker
        }
        return isNew && !isDeferred && isForeground
    }

    private fun loopFor(request: MusicRequest): Int? {
        // The defeat screen has no loop, even over a restored match; its cue plays until the screen ends.
        val shared = request.sharedRound
        val scene =
            if (request.isDefeated) {
                null
            } else {
                journeyLoop?.takeIf { shared == null && request.state.route == AppRoute.Journey }
                    ?: gameMusicTrack(state = request.state, isLoopAllowed = true, sharedRound = shared)?.resourceId
            }
        // Moving on to another loop's scene ends the previous result cue, also where that loop is muted or the
        // host plays it. A shared phase change within the same scene keeps the cue.
        if (scene != null && scene != sceneLoop) stopCue()
        sceneLoop = scene
        // A result cue also ends with its shared round, even where Compose skipped the phases between two rounds and
        // the screen has no loop.
        val round = shared?.roundKey
        val startedIn = cueRound
        if (startedIn != null && round != null && round != startedIn) stopCue()
        if (isDefeatCue && !request.isDefeated) stopCue()
        // A muted loop continues where it stopped when music is turned back on.
        if (!request.isEnabled) loopPosition?.let { resumeAt = it }
        return scene?.takeIf { request.isEnabled && request.isLoopAllowed }
    }

    /**
     * Visibility is independent of the shared network clock and stops audio immediately on pause. On return, [current]
     * is the newest game state and [currentDefeat] the newest defeat key. Results and defeats that arrived in the
     * background are not announced.
     */
    fun setForeground(foreground: Boolean, current: GameState? = null, currentDefeat: String? = null) {
        val isFirstBinding = !isBound
        isBound = true
        if (isForeground == foreground) {
            // A controller created in the foreground, as after an Activity recreation, starts after what came before.
            if (isFirstBinding && foreground) currentDefeat?.let { observedDefeat = it }
            return
        }
        isForeground = foreground
        if (!foreground) {
            desiredLoop = null
            backgroundMarker = lastRequest?.run { state.resultMarker }
            loopPosition?.let { resumeAt = it }
            stopAll()
        } else {
            focus.beginForeground()
            lastRequest?.let { request -> apply(request = request, isReplay = true) }
            // A result deferred before leaving stays pending; newer ones arrived in the background.
            current?.resultMarker?.takeIf { it != backgroundMarker }?.let { observedResult = it }
            currentDefeat?.let { observedDefeat = it }
        }
    }

    fun wrongGuess() {
        if (!canPlayGameSound()) return
        ticks.stop()
        val player = tone ?: ToneGenerator(AudioManager.STREAM_MUSIC, WRONG_GUESS_VOLUME).also { tone = it }
        if (player.startTone(ToneGenerator.TONE_PROP_BEEP, WRONG_GUESS_DURATION_MS)) {
            wrongGuessStarts++
            beepEndsAtMs = SystemClock.uptimeMillis() + WRONG_GUESS_DURATION_MS
        }
    }

    /** A countdown tick is a game sound that yields: it never plays over a result or defeat cue or the beep. */
    fun countdownTick(isHigh: Boolean) {
        val isBeeping = SystemClock.uptimeMillis() < beepEndsAtMs
        if (!canPlayGameSound() || cue.isPlaying || isBeeping) return
        if (ticks.play(isHigh)) tickStarts++
    }

    private fun canPlayGameSound(): Boolean {
        if (isClosed || !isForeground || focus.isPaused) return false
        return audio.mode == AudioManager.MODE_NORMAL // Not while a call is ringing or active.
    }

    private fun acquirePlaybackFocus(): Boolean {
        if (isClosed || !isForeground) return false
        return focus.acquire() && !focus.isPaused
    }

    private fun playLoop(@RawRes resource: Int) {
        if (!acquirePlaybackFocus()) return
        if (loopResource == resource && loop != null) {
            syncLoopSpeed()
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
                loopVolume.attach(player)
                if (position != null) player.seekTo(position)
                player.start()
            }
        syncLoopSpeed()
    }

    // Only the gameplay loop hurries. Changing the tempo of a started player keeps it playing; the pitch stays.
    private fun syncLoopSpeed() {
        val player = loop ?: return
        val speed = if (isRushed && loopResource == GameMusicTrack.GAMEPLAY.resourceId) MUSIC_RUSH_SPEED else 1f
        runCatching {
            val params = player.playbackParams
            if (params.speed != speed) player.playbackParams = params.setSpeed(speed)
        }
    }

    private fun playCue(@RawRes resource: Int, isUnderVoice: Boolean = false) {
        ticks.stop()
        if (!canPlayGameSound()) {
            // A stopped loop may have left its focus for this cue.
            releaseIdleFocus()
            return
        }
        stopCue()
        cue.play(resource, isUnderVoice) {
            releaseIdleFocus()
            if (isJourneyCue) {
                isJourneyCue = false
                lastRequest?.let { request -> apply(request = request, isReplay = true) }
            }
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
                    true
                }
            }

    private fun stopLoop() {
        loopVolume.detach()
        loop?.stopAndRelease()
        loop = null
        loopResource = null
    }

    private fun stopCue() {
        cue.stop()
        isDefeatCue = false
        isJourneyCue = false
        cueRound = null
    }

    private fun releaseIdleFocus() {
        if (loop == null && !cue.isPlaying && !focus.isPaused) focus.end()
    }

    private fun stopAll(releaseFocus: Boolean = true) {
        stopLoop()
        stopCue()
        ticks.stop()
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
            audio.removeOnModeChangedListener(modeListener)
            // An Activity recreation can dispose the old composition after the new
            // controller has started. The old owner must never stop the new music.
            if (activeController === this) {
                stopAll()
                activeController = null
            } else {
                stopAll()
            }
            ticks.close()
        }

    companion object {
        private val ownershipLock = Any()
        private var activeController: GameMusicController? = null
    }
}
