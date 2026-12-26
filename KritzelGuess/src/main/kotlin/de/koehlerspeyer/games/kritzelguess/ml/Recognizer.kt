/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ml

import kotlinx.coroutines.flow.StateFlow

/** What the app's one recognition engine is doing. */
internal sealed interface EngineStatus {
    data object Stopped : EngineStatus

    data object Loading : EngineStatus

    data class Ready(val info: ClassifierInfo) : EngineStatus

    data class Failed(val error: Throwable) : EngineStatus
}

/** The app's one recognition engine as a sheet of paper sees it. It analyzes one drawing at a time. */
internal interface Recognizer {
    val status: StateFlow<EngineStatus>

    val isBusy: Boolean

    /**
     * Analyzes [request] and passes the answer to [onResult] on the main thread. Returns false when the engine is not
     * ready or still busy. An engine that stops meanwhile never delivers the answer.
     */
    fun submit(request: AnalysisRequest, onResult: (AnalysisRequest, AnalysisResult) -> Unit): Boolean
}
