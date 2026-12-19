/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ml

import de.koehlerspeyer.games.kritzelguess.data.LabelCatalog
import de.koehlerspeyer.games.kritzelguess.drawing.DrawingDocument
import de.koehlerspeyer.games.kritzelguess.drawing.DrawingSnapshot
import de.koehlerspeyer.games.kritzelguess.drawing.Stroke
import de.koehlerspeyer.games.kritzelguess.drawing.StrokePoint
import de.koehlerspeyer.games.kritzelguess.game.AnalysisToken
import de.koehlerspeyer.games.kritzelguess.game.GamePhase
import de.koehlerspeyer.games.kritzelguess.game.GameState
import de.koehlerspeyer.games.kritzelguess.game.sampleDrawing
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class InferenceCoordinatorTest {
    private fun request(revision: Long = 1) =
        AnalysisRequest(
            AnalysisToken(sessionId = 1, roundId = 1, editEpoch = 1, drawingRevision = revision),
            DrawingSnapshot(listOf(Stroke(listOf(StrokePoint(1f, 1f, 0)), 24f)), revision, 1),
        )

    @Test
    fun sequentialWorkAndDisposal() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        var running = 0
        var maxRunning = 0
        var calls = 0
        var isClosed = false
        var delivered = 0
        val events = mutableListOf<String>()
        // InferenceCoordinator owns the engine; these tests verify its disposal timing.
        @Suppress("MissingUseCall")
        val engine =
            object : AnalysisEngine {
                override val info = ClassifierInfo(LabelCatalog.parse("cat\nfish"), true)

                override suspend fun analyze(request: AnalysisRequest): AnalysisResult {
                    running++
                    maxRunning = maxOf(a = maxRunning, b = running)
                    calls++
                    events.add("run")
                    delay(500)
                    running--
                    events.add("finish")
                    return AnalysisResult(listOf(Prediction("cat", .85f)), WritingDetection.Unavailable)
                }

                override fun close() {
                    assertEquals(0, running)
                    isClosed = true
                    events.add("close")
                }
            }
        val worker =
            InferenceCoordinator(
                workerDispatcher = dispatcher,
                callbackDispatcher = dispatcher,
                create = { engine },
                callbacks =
                    InferenceCallbacks(
                        onReady = {},
                        onResult = { _, _ -> delivered++ },
                        onError = { throw it },
                    ),
            )
        runCurrent()
        assertTrue(worker.submit(request()))
        repeat(20) { assertFalse(worker.submit(request(it + 2L))) }
        runCurrent()
        worker.stop()
        assertFalse(worker.submit(request(30)))
        assertFalse(isClosed)
        advanceUntilIdle()
        assertEquals(1, maxRunning)
        assertEquals(1, calls)
        assertEquals(0, delivered)
        assertEquals(listOf("run", "finish", "close"), events)
    }

    @Test
    fun samplerUsesLatestDirtyInput() {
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

    /** A drawing without any match leaves its guess due, which must not remove the limit on model runs. */
    @Test
    fun overdueGuessKeepsSampleRate() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val samples = mutableListOf<Long>()
        // InferenceCoordinator owns the engine and closes it after stop.
        @Suppress("MissingUseCall")
        val engine =
            object : AnalysisEngine {
                override val info = ClassifierInfo(LabelCatalog.parse("cat"), false)

                override suspend fun analyze(request: AnalysisRequest): AnalysisResult {
                    samples += request.token.sampledAtElapsedMs
                    return AnalysisResult(emptyList(), WritingDetection.Unavailable)
                }

                override fun close() = Unit
            }
        val worker =
            InferenceCoordinator(
                workerDispatcher = dispatcher,
                callbackDispatcher = dispatcher,
                create = { engine },
                callbacks = InferenceCallbacks(onReady = {}, onResult = { _, _ -> }, onError = { throw it }),
            )
        runCurrent()
        val document = DrawingDocument()
        val sampler = InferenceSampler(500)
        document.begin(x = 0f, y = 0f, time = 0)
        for (now in 0L..7000L step 50) {
            document.append(x = now.toFloat(), y = 0f, time = now)
            val state =
                GameState(
                    phase = GamePhase.Drawing,
                    isPaused = false,
                    startedAtMillis = 0,
                    nextGuessAtMs = 5200,
                    drawingRevision = document.revision,
                )
            worker.sampleDrawing(state = state, document = document, sampler = sampler, now = now)
            runCurrent()
        }
        worker.stop()
        advanceUntilIdle()
        assertEquals((0L..5000L step 500) + (5200L..6700L step 500), samples)
    }

    @Test
    fun failureStopsAndCloses() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        var errors = 0
        var isClosed = false
        // InferenceCoordinator owns the engine; these tests verify its disposal timing.
        @Suppress("MissingUseCall")
        val engine =
            object : AnalysisEngine {
                override val info = ClassifierInfo(LabelCatalog.parse("cat"), false)

                override suspend fun analyze(request: AnalysisRequest): AnalysisResult = error("Native failure")

                override fun close() {
                    isClosed = true
                }
            }
        val worker =
            InferenceCoordinator(
                workerDispatcher = dispatcher,
                callbackDispatcher = dispatcher,
                create = { engine },
                callbacks =
                    InferenceCallbacks(
                        onReady = {},
                        onResult = { _, _ -> fail("No fake success") },
                        onError = { errors++ },
                    ),
            )
        runCurrent()
        worker.submit(request())
        advanceUntilIdle()
        assertEquals(1, errors)
        assertTrue(isClosed)
        assertFalse(worker.submit(request(2)))
    }

    @Test
    fun initFailureReleasesDispatcher() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        var message = ""
        var isReleased = false
        InferenceCoordinator(
            workerDispatcher = dispatcher,
            callbackDispatcher = dispatcher,
            create = { error("bad assets") },
            releaseDispatcher = { isReleased = true },
            callbacks =
                InferenceCallbacks(
                    onReady = {},
                    onResult = { _, _ -> fail() },
                    onError = { message = it.message.orEmpty() },
                ),
        )
        advanceUntilIdle()
        assertEquals("bad assets", message)
        assertTrue(isReleased)
    }

    @Test
    fun demoCannotFabricatePredictions() = runTest {
        val catalog = LabelCatalog.parse(listOf("cat", "fish", "tree", "apple").joinToString("\n"))
        MockDoodleClassifier(catalog).use { demo ->
            assertTrue(demo.predictions().isEmpty())
        }
    }
}
