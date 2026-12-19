/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.game

import de.koehlerspeyer.games.kritzelguess.drawing.DrawingDocument
import de.koehlerspeyer.games.kritzelguess.ml.AnalysisRequest
import de.koehlerspeyer.games.kritzelguess.ml.InferenceCoordinator
import de.koehlerspeyer.games.kritzelguess.ml.InferenceSampler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

private const val STATE_TICK_INTERVAL_MS = 50L

internal fun CoroutineScope.gameTicker(onTick: () -> Unit): Job = launch {
    while (isActive) {
        delay(STATE_TICK_INTERVAL_MS)
        onTick()
    }
}

/** Timed games and practice sample the same ink. Only the guess cadence determines when to bypass throttling. */
internal fun InferenceCoordinator.sampleDrawing(
    state: GameState,
    document: DrawingDocument,
    sampler: InferenceSampler,
    now: Long,
) {
    val elapsed = RoundTransitions.elapsed(state, now)
    if (!isBusy && sampler.due(now, state.token, guessDueAtMs = now - elapsed + state.nextGuessAtMs)) {
        val request = AnalysisRequest(state.token.copy(sampledAtElapsedMs = elapsed), document.snapshot())
        if (submit(request)) sampler.submitted(now, state.token)
    }
}
