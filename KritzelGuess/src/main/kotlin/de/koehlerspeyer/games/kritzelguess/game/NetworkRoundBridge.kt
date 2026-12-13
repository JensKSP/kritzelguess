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

    // When a resume that follows the host's longer pause takes effect.
    private var resumeAtMs: Long? = null
    private var recordingPauseMs = 0L
    private var recordingStartedAtMs: Long? = null

    fun prepare(round: LocalMultiplayerRound) {
        scheduledStart = null
        isPaused = false
        pausedAtMs = null
        resumeAtMs = null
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
        pausedAtMs = null
        resumeAtMs = null
        recordingStartedAtMs = null
        recordingPauseMs = 0
    }

    fun pause() {
        resumeAtMs = null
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
     * round counts the host's pause rather than the pause measured here, which ends when the resume message arrives. A
     * pending start then moves to the shared start, and a drawing round's time left, last seconds and end follow the
     * shared schedule that every device counts down to. When the host paused longer, as after a late pause message, the
     * round stays paused until the host's pause would have ended, so it never draws while its clock stands still.
     */
    fun resume(sharedStartMs: Long? = null) {
        val pausedAt = pausedAtMs ?: return
        val pause =
            sharedPauseMs(
                state = state.value,
                pendingStartMs = scheduledStart,
                pausedAt = pausedAt,
                sharedStartMs = sharedStartMs,
            ) ?: (clock.nowMs() - pausedAt).coerceAtLeast(0)
        resumeAtMs = pausedAt + pause
        finishResume()
    }

    private fun finishResume() {
        val pausedAt = pausedAtMs ?: return
        val resumeAt = resumeAtMs?.takeIf { it <= clock.nowMs() } ?: return
        val pause = resumeAt - pausedAt
        // The round's clock, its pending start and its recording all count the same pause, so they never part.
        scheduledStart = scheduledStart?.plus(pause)
        if (recordingStartedAtMs != null) {
            recordingPauseMs += pause
        }
        pausedAtMs = null
        resumeAtMs = null
        isPaused = false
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

// The pause that puts this device's round on the shared schedule. A late resume message makes it shorter than the
// pause measured here, and a late pause message makes it longer.
private fun sharedPauseMs(state: GameState, pendingStartMs: Long?, pausedAt: Long, sharedStartMs: Long?): Long? {
    val pause =
        when {
            sharedStartMs == null -> null
            pendingStartMs != null -> sharedStartMs - pendingStartMs
            state.phase == GamePhase.Drawing && state.isPaused -> sharedStartMs + state.accumulatedMs - pausedAt
            else -> null
        }
    return pause?.coerceAtLeast(0)
}
