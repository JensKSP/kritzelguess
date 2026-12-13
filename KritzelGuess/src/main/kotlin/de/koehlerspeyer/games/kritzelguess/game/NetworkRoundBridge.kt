/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.game

import de.koehlerspeyer.games.kritzelguess.drawing.DrawingDocument
import de.koehlerspeyer.games.kritzelguess.drawing.startRecording
import de.koehlerspeyer.games.kritzelguess.ml.DrawingDifficulty
import de.koehlerspeyer.games.kritzelguess.ml.InferenceCoordinator
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Local real-inference preparation and clock scheduling, independent of the network transport. */
internal class NetworkRoundBridge(
    private val state: MutableStateFlow<GameState>,
    private val clock: MonotonicClock,
    private val document: DrawingDocument,
    private val reducer: GameReducer,
    private val callbacks: NetworkRoundCallbacks,
) {
    var isPreparing = false
        private set

    private var isWarmupQueued = false
    private var scheduledStart: Long? = null
    var isPaused = false
        private set

    private var pausedAtMs: Long? = null

    private val pendingResumeAtMs = MutableStateFlow<Long?>(null)

    /**
     * When a resume that waits out the host's longer pause takes effect on this device's clock, or null when none
     * waits. The round stays paused until then, so the pause stays on screen.
     */
    val resumeAtMs: StateFlow<Long?> = pendingResumeAtMs.asStateFlow()

    // The signed shift that the waiting resume moves the round's clock and recording by.
    private var pendingShiftMs = 0L

    // Whether this device's round had started by its own clock while the match still counted down, its canvas hidden,
    // when it paused. Remembered across the pause: the match may have moved on by the time the resume arrives.
    private var isStartHidden = false
    private var recordingPauseMs = 0L
    private var recordingStartedAtMs: Long? = null

    fun prepare(round: LocalMultiplayerRound) {
        scheduledStart = null
        isPaused = false
        isStartHidden = false
        pausedAtMs = null
        pendingResumeAtMs.value = null
        recordingPauseMs = 0
        recordingStartedAtMs = null
        isPreparing = true
        isWarmupQueued = false
        callbacks.resetPending()
        val isReload =
            callbacks.worker() == null || state.value.selectedModel != round.difficulty || state.value.error != null
        if (isReload) {
            callbacks.activate(round.difficulty)
        }
        document.reset()
        state.value = state.value.forNetworkRound(round).copy(isLoading = true)
        callbacks.synchronize()
        requestWarmup()
    }

    /** A restarted worker must complete its own warmup before becoming ready again. */
    fun workerReady() {
        if (!state.value.isNetworkGame) return
        isPreparing = true
        isWarmupQueued = false
        state.value = state.value.copy(isLoading = true)
    }

    fun start(localStartAtMs: Long): Boolean {
        val current = state.value
        val isNetworkReady = current.isNetworkGame && !current.isDemo
        val isValidStart = current.isRoundStartEnabled && localStartAtMs >= 0
        if (!isNetworkReady || !isValidStart) {
            return false
        }
        scheduledStart = localStartAtMs
        tick()
        return true
    }

    fun tick() {
        requestWarmup()
        finishResume()
        val start = scheduledStart ?: return
        val isReady = !state.value.isLoading && state.value.error == null
        if (isPaused || clock.nowMs() < start || !isReady) return
        scheduledStart = null
        recordingStartedAtMs = start
        recordingPauseMs = 0
        document.startRecording(start, ::activeClockMs)
        callbacks.accept(reducer.startRound(state.value.copy(isPaused = false), start))
    }

    fun reset() {
        scheduledStart = null
        isPreparing = false
        isWarmupQueued = false
        isPaused = false
        isStartHidden = false
        pausedAtMs = null
        pendingResumeAtMs.value = null
        recordingStartedAtMs = null
        recordingPauseMs = 0
    }

    /**
     * Pauses the round. [isCountingDown] tells whether the match still counts down to the shared start, so that a round
     * already started here by its own clock is hidden behind the countdown.
     */
    fun pause(isCountingDown: Boolean = false) {
        pendingResumeAtMs.value = null
        if (isCountingDown && state.value.phase == GamePhase.Drawing) isStartHidden = true
        if (!isPaused && state.value.isNetworkGame) {
            val now = clock.nowMs()
            pausedAtMs = now
            isPaused = true
            document.finish()
            // Discard pending inference across this pause and resample preserved ink after resume.
            document.invalidate()
            callbacks.accept(reducer.pause(state.value, now))
            callbacks.synchronize()
        }
    }

    /**
     * Ends a pause. With [sharedStartMs], the shared round's start on this device's clock after the host's pauses, the
     * round follows the shared schedule that every device counts down to, rather than the pause measured here, which
     * ends when the resume message arrives:
     * - A pending start takes no ink, so it continues at once and moves to the shared start, earlier or later.
     * - A round that started here by its own clock while the match still counted down, as when the host paused in its
     *   countdown and the pause reached this device after its own start, ran while the countdown hid the canvas. It
     *   waits for the shared start again, with no time used.
     * - A drawing round moves by the signed shift to the shared schedule: its time left, last seconds and end follow
     *   it. The shift may be shorter than the pause measured here, or even negative after a clock-offset correction.
     *   When it is longer, as after a late pause message, the round stays paused until the host's pause would have
     *   ended, so it never draws while its clock stands still.
     */
    fun resume(sharedStartMs: Long? = null) {
        val pausedAt = pausedAtMs ?: return
        val now = clock.nowMs()
        if (isStartHidden && sharedStartMs != null && state.value.phase == GamePhase.Drawing) {
            callbacks.resetPending()
            document.reset()
            recordingStartedAtMs = null
            recordingPauseMs = 0
            state.value = state.value.beforeStart()
            scheduledStart = sharedStartMs
        }
        val pendingStart = scheduledStart
        if (pendingStart != null) {
            scheduledStart = sharedStartMs ?: pendingStart + now - pausedAt
            pendingShiftMs = 0
            pendingResumeAtMs.value = now
        } else {
            pendingShiftMs =
                sharedDrawingShiftMs(state.value, pausedAt, sharedStartMs) ?: (now - pausedAt).coerceAtLeast(0)
            pendingResumeAtMs.value = pausedAt + pendingShiftMs
        }
        finishResume()
    }

    private fun finishResume() {
        if (pausedAtMs == null) return
        val resumeAt = pendingResumeAtMs.value?.takeIf { it <= clock.nowMs() } ?: return
        // The round's clock and its recording move by the same signed shift, so they never part.
        if (recordingStartedAtMs != null) {
            recordingPauseMs += pendingShiftMs
        }
        pausedAtMs = null
        pendingResumeAtMs.value = null
        isPaused = false
        isStartHidden = false
        // The budget is checked at once: a resume that arrives after the shared deadline ends the round rather than
        // opening the drawing again until the next tick.
        callbacks.accept(reducer.tick(reducer.resume(state.value, resumeAt), clock.nowMs()))
        callbacks.synchronize()
    }

    fun activeClockMs(): Long = (pausedAtMs ?: clock.nowMs()) - recordingPauseMs

    fun recordingEndAtMs(): Long =
        recordingStartedAtMs?.let { start ->
            minOf(a = activeClockMs(), b = start + state.value.roundDurationMs)
        } ?: activeClockMs()

    private fun requestWarmup() {
        val isRequested = isPreparing && !isWarmupQueued
        val isAvailable = state.value.isNetworkGame && state.value.error == null
        if (!isRequested || !isAvailable) return
        val coordinator = callbacks.worker() ?: return
        val roundId = state.value.roundId
        isWarmupQueued = coordinator.warmUp {
            if (callbacks.worker() === coordinator && state.value.isNetworkGame && state.value.roundId == roundId) {
                isPreparing = false
                isWarmupQueued = false
                state.value = state.value.copy(isLoading = false)
                callbacks.synchronize()
            }
        }
    }
}

internal data class NetworkRoundCallbacks(
    val worker: () -> InferenceCoordinator?,
    val activate: (DrawingDifficulty) -> Unit,
    val resetPending: () -> Unit,
    val accept: (GameState) -> Unit,
    val synchronize: () -> Unit,
)

// The signed shift that puts this device's drawing round on the shared schedule. A late resume message makes it shorter
// than the pause measured here, and a late pause message makes it longer. A clock-offset correction since the round was
// scheduled adds to it, and can make it negative, so it is never clamped.
private fun sharedDrawingShiftMs(state: GameState, pausedAt: Long, sharedStartMs: Long?): Long? =
    sharedStartMs
        ?.takeIf { state.phase == GamePhase.Drawing && state.isPaused }
        ?.let {
            it + state.accumulatedMs - pausedAt
        }

// The round as it stood before its start, still paused: the start sets everything else again.
private fun GameState.beforeStart(): GameState =
    copy(
        phase = GamePhase.WaitingToDraw,
        startedAtMillis = null,
        accumulatedMs = 0,
        elapsedMilliseconds = 0,
        roundTimeLeftMs = roundDurationMs,
    )
