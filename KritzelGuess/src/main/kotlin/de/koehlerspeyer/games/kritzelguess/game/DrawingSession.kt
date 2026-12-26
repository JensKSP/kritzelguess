/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.game

import de.koehlerspeyer.games.kritzelguess.drawing.DrawingDocument
import de.koehlerspeyer.games.kritzelguess.drawing.DrawingSnapshot
import de.koehlerspeyer.games.kritzelguess.ml.AnalysisRequest
import de.koehlerspeyer.games.kritzelguess.ml.AnalysisResult
import de.koehlerspeyer.games.kritzelguess.ml.InferenceSampler
import de.koehlerspeyer.games.kritzelguess.ml.Recognizer

/**
 * One sheet of paper and how often it is shown to the [recognizer]. The regular game and the picture journey each keep
 * their own paper and share the recognizer.
 */
internal class DrawingSession(private val recognizer: Recognizer, config: GameConfig) {
    val document = DrawingDocument(config.brushWidth)
    private val sampler = InferenceSampler(config.sampleIntervalMs)

    /** Puts down blank paper. Answers about the previous drawing no longer match its tokens. */
    fun reset() {
        document.reset()
        sampler.reset()
    }

    fun restore(drawing: DrawingSnapshot) {
        document.restore(drawing)
        sampler.reset()
    }

    /** The next sample is due at once. A replaced engine never answers about the drawing that it was shown last. */
    fun forgetSamples() = sampler.reset()

    /** Timed games and untimed drawing sample the same ink. Only a due guess bypasses the sampling interval. */
    fun sample(state: GameState, now: Long, onResult: (AnalysisRequest, AnalysisResult) -> Unit) {
        val elapsed = RoundTransitions.elapsed(state, now)
        if (recognizer.isBusy || !sampler.due(now, state.token, guessDueAtMs = now - elapsed + state.nextGuessAtMs)) {
            return
        }
        val request = AnalysisRequest(state.token.copy(sampledAtElapsedMs = elapsed), document.snapshot())
        if (recognizer.submit(request, onResult)) sampler.submitted(now, state.token)
    }
}
