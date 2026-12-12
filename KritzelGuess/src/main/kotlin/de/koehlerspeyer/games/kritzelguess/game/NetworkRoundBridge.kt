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
    private var recordingPauseMs = 0L
    private var recordingStartedAtMs: Long? = null

    fun prepare(round: LocalMultiplayerRound) {
        scheduledStart = null
        isPaused = false
        pausedAtMs = null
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
        recordingStartedAtMs = null
        recordingPauseMs = 0
    }

    fun pause() {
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
     * Ends a pause. With [sharedDeadlineMs], the shared round's deadline on this device's clock, a drawing round counts
     * the host's pause rather than the pause measured here, which ends when the resume message arrives. Its time left,
     * its last seconds and its end then follow the shared countdown that every device ticks to. A longer shared pause
     * holds the round's clock for a moment after the resume.
     */
    fun resume(sharedDeadlineMs: Long? = null) {
        val pausedAt = pausedAtMs ?: return
        val now = clock.nowMs()
        val measured = (now - pausedAt).coerceAtLeast(0)
        val duration = sharedPauseMs(pausedAt, sharedDeadlineMs) ?: measured
        scheduledStart = scheduledStart?.plus(measured)
        if (recordingStartedAtMs != null) {
            // The recording's clock never runs backward, so it counts at most the pause measured here.
            recordingPauseMs += minOf(a = duration, b = measured)
        }
        pausedAtMs = null
        isPaused = false
        callbacks.accept(reducer.resume(state.value, pausedAt + duration))
        callbacks.synchronize()
    }

    // The pause after which this device's drawing round ends at the shared deadline. A late resume message makes it
    // shorter than the pause measured here; a late pause message makes it longer.
    private fun sharedPauseMs(pausedAt: Long, sharedDeadlineMs: Long?): Long? {
        val current = state.value
        val isPausedDrawing = current.phase == GamePhase.Drawing && current.isPaused
        if (sharedDeadlineMs == null || !isPausedDrawing) return null
        val leftAtPause = current.roundDurationMs - current.accumulatedMs
        return (sharedDeadlineMs - leftAtPause - pausedAt).coerceAtLeast(0)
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
