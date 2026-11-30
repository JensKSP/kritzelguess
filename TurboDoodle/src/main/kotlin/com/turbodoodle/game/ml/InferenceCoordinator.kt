/*
 * Copyright (c) 2026 Jens Köhler <jens+turbodoodle@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package com.turbodoodle.game.ml

import com.turbodoodle.game.data.LabelCatalog
import com.turbodoodle.game.drawing.DrawingSnapshot
import com.turbodoodle.game.game.AnalysisToken
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.*
import kotlinx.coroutines.channels.Channel

/** Inference deliberately has no target/prompt field: the model receives drawing pixels only. */
data class AnalysisRequest(val token: AnalysisToken, val drawing: DrawingSnapshot)

data class AnalysisResult(val predictions: List<Prediction>, val writing: WritingDetection)

data class ClassifierInfo(val catalog: LabelCatalog, val demo: Boolean)

interface AnalysisEngine : AutoCloseable {
    val info: ClassifierInfo

    suspend fun analyze(request: AnalysisRequest): AnalysisResult
}

/**
 * One worker owns initialization, render/ML calls and close. No cancelled ViewModel scope is needed for cleanup. Stop
 * invalidates delivery immediately but lets native work finish.
 */
class InferenceCoordinator(
    workerDispatcher: CoroutineDispatcher,
    private val callbackDispatcher: CoroutineDispatcher,
    create: suspend () -> AnalysisEngine,
    onReady: (ClassifierInfo) -> Unit,
    onResult: (AnalysisRequest, AnalysisResult) -> Unit,
    onError: (Throwable) -> Unit,
    releaseDispatcher: () -> Unit = {},
) {
    private val stopping = AtomicBoolean(false)
    private val busy = AtomicBoolean(true)
    private val requests = Channel<AnalysisRequest>(capacity = 1)
    private val scope = CoroutineScope(SupervisorJob() + workerDispatcher)
    val completion: Job =
        scope
            .launch {
                var engine: AnalysisEngine? = null
                try {
                    if (stopping.get()) return@launch
                    engine = create()
                    withContext(callbackDispatcher) {
                        if (!stopping.get()) {
                            onReady(engine.info)
                            busy.set(false)
                        }
                    }
                    for (request in requests) {
                        if (stopping.get()) break
                        val result = engine.analyze(request)
                        withContext(callbackDispatcher) {
                            if (!stopping.get()) onResult(request, result)
                            busy.set(false)
                        }
                    }
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (failure: Throwable) {
                    if (failure is VirtualMachineError || failure is ThreadDeath) throw failure
                    if (!stopping.get()) withContext(callbackDispatcher) { onError(failure) }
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
            .also { job ->
                job.invokeOnCompletion {
                    scope.cancel()
                    releaseDispatcher()
                }
            }

    fun submit(request: AnalysisRequest): Boolean {
        if (stopping.get() || !busy.compareAndSet(false, true)) return false
        if (requests.trySend(request).isSuccess) return true
        busy.set(false)
        return false
    }

    fun stop() {
        stopping.set(true)
        requests.close()
    }

    val isBusy
        get() = busy.get()
}

/** Sample time, not debounce. Only the latest dirty version is captured by the caller. */
class InferenceSampler(private val intervalMs: Long) {
    private var lastSampleMs = Long.MIN_VALUE
    private var lastToken: AnalysisToken? = null

    fun due(nowMs: Long, token: AnalysisToken): Boolean =
        token != lastToken && (lastSampleMs == Long.MIN_VALUE || nowMs - lastSampleMs >= intervalMs)

    fun submitted(nowMs: Long, token: AnalysisToken) {
        lastSampleMs = nowMs
        lastToken = token
    }

    fun reset() {
        lastSampleMs = Long.MIN_VALUE
        lastToken = null
    }
}
