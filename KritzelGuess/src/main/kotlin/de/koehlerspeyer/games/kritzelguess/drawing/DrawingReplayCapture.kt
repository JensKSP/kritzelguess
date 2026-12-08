/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.drawing

import kotlin.math.abs

/** Optional replay lifecycle stays separate from the drawing document's ink-editing operations. */
internal class DrawingReplayCapture(private val brushWidth: Float, private val onFrozen: () -> Unit) {
    private var viewportBounds = DrawingBounds()
    var recorder: DrawingReplayRecorder? = null
        private set

    fun setBounds(bounds: DrawingBounds) {
        val hasValidSize = bounds.width > 0f && bounds.height > 0f
        val hasValidCoordinates =
            listOf(bounds.left, bounds.top, bounds.right, bounds.bottom).all {
                it.isFinite() && abs(it) <= DrawingReplayLimits.MAX_COORDINATE
            }
        if (hasValidSize && hasValidCoordinates) {
            viewportBounds = bounds
        }
    }

    fun start(startedAtMs: Long, clock: () -> Long) {
        recorder =
            DrawingReplayRecorder(
                startedAtMs = startedAtMs,
                clock = clock,
                brushWidth = brushWidth,
                bounds = viewportBounds,
            )
    }

    fun snapshot(): DrawingReplay? = recorder?.snapshot()

    fun finish(endedAtMs: Long): DrawingReplay? {
        val recording = recorder ?: return null
        val isAlreadyFinished = recording.isFinished
        return recording.finish(endedAtMs).also {
            if (!isAlreadyFinished) onFrozen()
        }
    }

    fun stop() {
        recorder = null
    }
}

internal fun DrawingDocument.setViewportBounds(bounds: DrawingBounds) = replayCapture.setBounds(bounds)

internal fun DrawingDocument.startRecording(startedAtMs: Long, clock: () -> Long) =
    replayCapture.start(startedAtMs, clock)

internal fun DrawingDocument.recordedReplay(): DrawingReplay? = replayCapture.snapshot()

internal fun DrawingDocument.finishRecording(endedAtMs: Long): DrawingReplay? = replayCapture.finish(endedAtMs)

internal fun DrawingDocument.stopRecording() = replayCapture.stop()
