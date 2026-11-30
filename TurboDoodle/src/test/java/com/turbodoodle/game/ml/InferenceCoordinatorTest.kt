/*
 * Copyright (c) 2026 Jens Köhler <jens+turbodoodle@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package com.turbodoodle.game.ml

import com.turbodoodle.game.data.LabelCatalog
import com.turbodoodle.game.drawing.*
import com.turbodoodle.game.game.AnalysisToken
import kotlinx.coroutines.*
import kotlinx.coroutines.test.*
import org.junit.Assert.*
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class InferenceCoordinatorTest {
    private fun request(revision: Long = 1) =
        AnalysisRequest(
            AnalysisToken(1, 1, 1, revision),
            DrawingSnapshot(listOf(Stroke(listOf(StrokePoint(1f, 1f, 0)), 24f)), revision, 1),
        )

    @Test
    fun slowWorkNeverOverlapsAndDisposalClosesAfterRun() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        var running = 0
        var maxRunning = 0
        var calls = 0
        var closed = false
        var delivered = 0
        val events = mutableListOf<String>()
        val engine =
            object : AnalysisEngine {
                override val info = ClassifierInfo(LabelCatalog.parse("cat\nfish"), true)

                override suspend fun analyze(request: AnalysisRequest): AnalysisResult {
                    running++
                    maxRunning = maxOf(maxRunning, running)
                    calls++
                    events.add("run")
                    delay(500)
                    running--
                    events.add("finish")
                    return AnalysisResult(listOf(Prediction("cat", .85f)), WritingDetection.Unavailable)
                }

                override fun close() {
                    assertEquals(0, running)
                    closed = true
                    events.add("close")
                }
            }
        val worker = InferenceCoordinator(dispatcher, dispatcher, { engine }, {}, { _, _ -> delivered++ }, { throw it })
        runCurrent()
        assertTrue(worker.submit(request()))
        repeat(20) { assertFalse(worker.submit(request(it + 2L))) }
        runCurrent()
        worker.stop()
        assertFalse(worker.submit(request(30)))
        assertFalse(closed)
        advanceUntilIdle()
        assertEquals(1, maxRunning)
        assertEquals(1, calls)
        assertEquals(0, delivered)
        assertEquals(listOf("run", "finish", "close"), events)
    }

    @Test
    fun samplerTakesLatestFinalDirtyVersionButNeverRepeatsCleanInput() {
        val sampler = InferenceSampler(150)
        val first = request().token
        assertTrue(sampler.due(0, first))
        sampler.submitted(0, first)
        assertFalse(sampler.due(500, first))
        val last = first.copy(drawingRevision = 50)
        assertFalse(sampler.due(149, last))
        assertTrue(sampler.due(150, last))
        sampler.submitted(150, last)
        assertFalse(sampler.due(1000, last))
        assertTrue(sampler.due(1000, last.copy(editEpoch = 2)))
    }

    @Test
    fun runtimeFailureStopsAndClosesWithoutFakeSuccess() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        var errors = 0
        var closed = false
        val engine =
            object : AnalysisEngine {
                override val info = ClassifierInfo(LabelCatalog.parse("cat"), false)

                override suspend fun analyze(request: AnalysisRequest): AnalysisResult = error("Native failure")

                override fun close() {
                    closed = true
                }
            }
        val worker =
            InferenceCoordinator(
                dispatcher,
                dispatcher,
                { engine },
                {},
                { _, _ -> fail("No fake success") },
                { errors++ },
            )
        runCurrent()
        worker.submit(request())
        advanceUntilIdle()
        assertEquals(1, errors)
        assertTrue(closed)
        assertFalse(worker.submit(request(2)))
    }

    @Test
    fun initializationFailureIsReportedAndDispatcherReleased() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        var message = ""
        var released = false
        InferenceCoordinator(
            dispatcher,
            dispatcher,
            { error("bad assets") },
            {},
            { _, _ -> fail() },
            { message = it.message.orEmpty() },
            { released = true },
        )
        advanceUntilIdle()
        assertEquals("bad assets", message)
        assertTrue(released)
    }

    @Test
    fun missingModelDemoNeverReceivesTargetOrFabricatesPredictions() = runTest {
        val catalog = LabelCatalog.parse("cat\nfish\ntree\napple")
        val demo = MockDoodleClassifier(catalog)
        assertTrue(demo.predictions().isEmpty())
    }
}
