/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ml

import de.koehlerspeyer.games.kritzelguess.game.InferenceMode
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExecutorCoroutineDispatcher
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * The app's one recognition engine. Its owner starts, replaces and stops it and hears about it through [callbacks];
 * everyone else sees a [Recognizer]. Main-thread owned.
 */
internal class RecognitionEngine(
    private val createEngine: (InferenceMode, DrawingDifficulty) -> AnalysisEngine,
    private val workerDispatcherFactory: () -> CoroutineDispatcher,
    private val callbacks: InferenceCallbacks,
) : Recognizer {
    private val mutableStatus = MutableStateFlow<EngineStatus>(EngineStatus.Stopped)
    override val status = mutableStatus.asStateFlow()

    // A failed worker stays here until the next start or stop, because it may still be closing its native engine.
    private var worker: InferenceCoordinator? = null
    private var retirement: Job? = null

    override val isBusy
        get() = worker?.isBusy == true

    /** Replaces the current worker. The new one loads its engine only after every earlier one has closed. */
    fun start(mode: InferenceMode, difficulty: DrawingDifficulty) {
        retire()
        mutableStatus.value = EngineStatus.Loading
        val dispatcher = workerDispatcherFactory()
        worker =
            InferenceCoordinator(
                workerDispatcher = dispatcher,
                callbackDispatcher = Dispatchers.Main.immediate,
                previous = retirement,
                create = { createEngine(mode, difficulty) },
                releaseDispatcher = { (dispatcher as? ExecutorCoroutineDispatcher)?.close() },
                callbacks =
                    InferenceCallbacks(
                        onReady = { info ->
                            mutableStatus.value = EngineStatus.Ready(info)
                            callbacks.onReady(info)
                        },
                        onError = ::fail,
                    ),
            )
    }

    fun stop() {
        retire()
        mutableStatus.value = EngineStatus.Stopped
    }

    /** Also for an owner that cannot use the loaded engine, for example because its catalog lacks the prompt. */
    fun fail(error: Throwable) {
        worker?.stop()
        mutableStatus.value = EngineStatus.Failed(error)
        callbacks.onError(error)
    }

    override fun submit(request: AnalysisRequest, onResult: (AnalysisRequest, AnalysisResult) -> Unit): Boolean =
        worker?.submit(request, onResult) == true

    /** Runs the loaded engine once without a drawing. Returns false when it is not ready or still busy. */
    fun warmUp(ready: () -> Unit): Boolean = worker?.warmUp(ready) == true

    private fun retire() {
        val retired = worker ?: return
        retired.stop()
        retirement = retired.completion
        worker = null
    }
}
