/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ml

import de.koehlerspeyer.games.kritzelguess.data.LabelCatalog
import de.koehlerspeyer.games.kritzelguess.drawing.DrawingSnapshot
import de.koehlerspeyer.games.kritzelguess.game.AnalysisToken
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Inference deliberately has no target/prompt field: the model receives drawing pixels only. */
internal data class AnalysisRequest(
    val token: AnalysisToken,
    val drawing: DrawingSnapshot,
)

internal data class AnalysisResult(val predictions: List<Prediction>, val writing: WritingDetection)

internal data class ClassifierInfo(val catalog: LabelCatalog, val isDemo: Boolean)

internal data class InferenceCallbacks(
    val onReady: (ClassifierInfo) -> Unit,
    val onError: (Throwable) -> Unit,
)

internal interface AnalysisEngine : AutoCloseable {
    val info: ClassifierInfo

    suspend fun analyze(request: AnalysisRequest): AnalysisResult

    suspend fun warmUp() {
        // Engines without native initialization do not need a warmup pass.
    }
}

private sealed interface InferenceWork {
    data class Analyze(
        val request: AnalysisRequest,
        val onResult: (AnalysisRequest, AnalysisResult) -> Unit,
    ) : InferenceWork

    data class WarmUp(val ready: () -> Unit) : InferenceWork
}

/**
 * One worker owns initialization, render/ML calls and close. No cancelled ViewModel scope is needed for cleanup. Stop
 * invalidates delivery immediately but lets native work finish. Callers use the thread of [callbackDispatcher].
 */
internal class InferenceCoordinator(
    workerDispatcher: CoroutineDispatcher,
    private val callbackDispatcher: CoroutineDispatcher,
    create: suspend () -> AnalysisEngine,
    callbacks: InferenceCallbacks,
    releaseDispatcher: () -> Unit = {},
    private val previous: Job? = null,
) {
    private val stopping = AtomicBoolean(false)
    private val busy = AtomicBoolean(true)
    private val requests = Channel<InferenceWork>(capacity = 1)
    private val scope = CoroutineScope(SupervisorJob() + workerDispatcher)
    val completion: Job =
        scope
            .launch { runEngine(create, callbacks) }
            .also { job ->
                job.invokeOnCompletion {
                    scope.cancel()
                    releaseDispatcher()
                }
            }

    val isBusy
        get() = busy.get()

    // This worker boundary reports recoverable engine failures; cancellation and fatal JVM errors propagate.
    @Suppress("TooGenericExceptionCaught")
    private suspend fun runEngine(create: suspend () -> AnalysisEngine, callbacks: InferenceCallbacks) {
        var engine: AnalysisEngine? = null
        try {
            // A worker stopped before it began waits as well. Its successor only knows this one's completion.
            previous?.join()
            if (!stopping.get()) {
                engine = create()
                withContext(callbackDispatcher) {
                    if (!stopping.get()) {
                        // Idle first, so a drawing that waited for the engine can be submitted at once.
                        busy.set(false)
                        callbacks.onReady(engine.info)
                    }
                }
                processRequests(engine)
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (failure: Exception) {
            reportFailure(failure, callbacks)
        } catch (failure: LinkageError) {
            reportFailure(failure, callbacks)
        } finally {
            stopping.set(true)
            requests.close()
            try {
                engine?.close()
            } finally {
                busy.set(false)
            }
        }
    }

    private suspend fun processRequests(engine: AnalysisEngine) {
        for (work in requests) {
            if (stopping.get()) break
            when (work) {
                is InferenceWork.Analyze -> {
                    val result = engine.analyze(work.request)
                    withContext(callbackDispatcher) {
                        if (!stopping.get()) work.onResult(work.request, result)
                        busy.set(false)
                    }
                }
                is InferenceWork.WarmUp -> {
                    engine.warmUp()
                    withContext(callbackDispatcher) {
                        busy.set(false)
                        if (!stopping.get()) work.ready()
                    }
                }
            }
        }
    }

    private suspend fun reportFailure(failure: Throwable, callbacks: InferenceCallbacks) {
        if (stopping.get()) return
        // The owner may have stopped this worker while the failure was on its way.
        withContext(callbackDispatcher) { if (!stopping.get()) callbacks.onError(failure) }
    }

    /** Answers to [onResult] alone, so drawings that share this worker never see each other's results. */
    fun submit(request: AnalysisRequest, onResult: (AnalysisRequest, AnalysisResult) -> Unit): Boolean {
        if (stopping.get() || !busy.compareAndSet(false, true)) return false
        val isSubmitted = requests.trySend(InferenceWork.Analyze(request, onResult)).isSuccess
        if (!isSubmitted) busy.set(false)
        return isSubmitted
    }

    fun warmUp(ready: () -> Unit): Boolean {
        if (stopping.get() || !busy.compareAndSet(false, true)) return false
        val isSubmitted = requests.trySend(InferenceWork.WarmUp(ready)).isSuccess
        if (!isSubmitted) busy.set(false)
        return isSubmitted
    }

    fun stop() {
        stopping.set(true)
        requests.close()
    }
}

/** Sample time, not debounce. Only the latest dirty version is captured by the caller. */
internal class InferenceSampler(private val intervalMs: Long) {
    private var lastSampleMs = Long.MIN_VALUE
    private var lastToken: AnalysisToken? = null

    /** A guess skips the interval only for the first sample after [guessDueAtMs], however long it stays due. */
    fun due(nowMs: Long, token: AnalysisToken, guessDueAtMs: Long = Long.MAX_VALUE): Boolean {
        val isFirstForGuess = guessDueAtMs in lastSampleMs + 1..nowMs
        return token != lastToken &&
            (isFirstForGuess || lastSampleMs == Long.MIN_VALUE || nowMs - lastSampleMs >= intervalMs)
    }

    fun submitted(nowMs: Long, token: AnalysisToken) {
        lastSampleMs = nowMs
        lastToken = token
    }

    fun reset() {
        lastSampleMs = Long.MIN_VALUE
        lastToken = null
    }
}
