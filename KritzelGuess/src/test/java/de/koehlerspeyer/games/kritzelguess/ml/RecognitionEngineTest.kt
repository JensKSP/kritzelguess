/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ml

import de.koehlerspeyer.games.kritzelguess.data.LabelCatalog
import de.koehlerspeyer.games.kritzelguess.drawing.DrawingSnapshot
import de.koehlerspeyer.games.kritzelguess.drawing.Stroke
import de.koehlerspeyer.games.kritzelguess.drawing.StrokePoint
import de.koehlerspeyer.games.kritzelguess.game.AnalysisToken
import de.koehlerspeyer.games.kritzelguess.game.InferenceMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestCoroutineScheduler
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/** The worker runs on its own scheduler, so a test decides when its answers reach the main thread. */
@OptIn(ExperimentalCoroutinesApi::class)
class RecognitionEngineTest {
    private val workers = TestCoroutineScheduler()
    private val events = mutableListOf<String>()
    private var loads = 0
    private var alive = 0
    private var maximumAlive = 0

    // RecognitionEngine owns every fake engine and closes it after stop.
    @Suppress("MissingUseCall")
    private val engine =
        RecognitionEngine(
            createEngine = { _, difficulty -> FakeEngine("${difficulty.name.lowercase()} ${++loads}") },
            workerDispatcherFactory = { StandardTestDispatcher(workers) },
            callbacks =
                InferenceCallbacks(
                    onReady = { events += "ready ${it.catalog.ids.single()}" },
                    onError = { events += "error ${it.message.orEmpty()}" },
                ),
        )

    private inner class FakeEngine(name: String) : AnalysisEngine {
        override val info = ClassifierInfo(LabelCatalog.parse(name), false)

        init {
            alive++
            maximumAlive = maxOf(a = maximumAlive, b = alive)
        }

        override suspend fun analyze(request: AnalysisRequest): AnalysisResult {
            delay(ANALYSIS_MS)
            if (request.drawing.isEmpty) error("no ink")
            return AnalysisResult(
                listOf(Prediction("revision ${request.token.drawingRevision}", 1f)),
                WritingDetection.Unavailable,
            )
        }

        override fun close() {
            alive--
        }
    }

    @Before
    fun setMain() {
        Dispatchers.setMain(StandardTestDispatcher())
    }

    @After
    fun resetMain() {
        Dispatchers.resetMain()
    }

    private fun TestScope.pump() {
        repeat(PUMPS) {
            workers.runCurrent()
            runCurrent()
        }
    }

    private fun start(difficulty: DrawingDifficulty = DrawingDifficulty.EASY) =
        engine.start(InferenceMode.REAL, difficulty)

    private fun request(revision: Long, hasInk: Boolean = true): AnalysisRequest {
        val ink = if (hasInk) listOf(Stroke(listOf(StrokePoint(x = 1f, y = 1f, timestampMs = 0)), 24f)) else emptyList()
        return AnalysisRequest(
            AnalysisToken(sessionId = 1, roundId = 1, editEpoch = 1, drawingRevision = revision),
            DrawingSnapshot(ink, revision, 1),
        )
    }

    @Test
    fun statusFollowsTheOwner() = runTest {
        assertEquals(EngineStatus.Stopped, engine.status.value)
        assertFalse(engine.submit(request(1)) { _, _ -> })
        start()
        assertEquals(EngineStatus.Loading, engine.status.value)
        assertTrue(engine.isBusy)
        assertFalse(engine.submit(request(1)) { _, _ -> })
        pump()
        assertEquals("easy 1", (engine.status.value as EngineStatus.Ready).info.catalog.ids.single())
        assertFalse(engine.isBusy)
        engine.stop()
        assertEquals(EngineStatus.Stopped, engine.status.value)
        pump()
        assertEquals(0, alive)
        assertEquals(listOf("ready easy 1"), events)
    }

    @Test
    fun oneEngineAtATime() = runTest {
        start()
        pump()
        assertTrue(engine.submit(request(1)) { _, _ -> events += "late answer" })
        pump()
        // The first engine still analyzes while it is replaced again and again, also before a worker could begin.
        start(DrawingDifficulty.MEDIUM)
        start(DrawingDifficulty.HARD)
        pump()
        start(DrawingDifficulty.MEDIUM)
        engine.stop()
        start(DrawingDifficulty.HARD)
        pump()
        assertEquals(EngineStatus.Loading, engine.status.value)
        assertEquals(1, loads)
        workers.advanceTimeBy(ANALYSIS_MS)
        pump()
        assertEquals(1, maximumAlive)
        assertEquals(1, alive)
        assertEquals(listOf("ready easy 1", "ready hard 2"), events)
        assertTrue(engine.status.value is EngineStatus.Ready)
    }

    @Test
    fun retiredWorkerIsNeverReady() = runTest {
        start()
        // The engine has loaded, but the news has not reached the main thread yet.
        workers.runCurrent()
        assertEquals(1, loads)
        engine.stop()
        pump()
        assertEquals(EngineStatus.Stopped, engine.status.value)
        assertTrue(events.isEmpty())
        assertEquals(0, alive)
    }

    @Test
    fun retiredResultIsIgnored() = runTest {
        start()
        pump()
        assertTrue(engine.submit(request(1)) { _, _ -> events += "late answer" })
        workers.advanceTimeBy(ANALYSIS_MS)
        workers.runCurrent()
        start(DrawingDifficulty.HARD)
        pump()
        assertEquals(listOf("ready easy 1", "ready hard 2"), events)
        // The replacement answers as usual.
        assertTrue(engine.submit(request(2)) { _, result -> events += result.predictions.single().label })
        workers.advanceTimeBy(ANALYSIS_MS)
        pump()
        assertEquals("revision 2", events.last())
    }

    @Test
    fun retiredErrorIsIgnored() = runTest {
        start()
        pump()
        assertTrue(engine.submit(request(1, hasInk = false)) { _, _ -> events += "late answer" })
        workers.advanceTimeBy(ANALYSIS_MS)
        workers.runCurrent()
        start(DrawingDifficulty.HARD)
        pump()
        assertEquals(listOf("ready easy 1", "ready hard 2"), events)
        assertTrue(engine.status.value is EngineStatus.Ready)
        assertEquals(1, maximumAlive)
    }

    @Test
    fun failureClosesAndStartsAgain() = runTest {
        start()
        pump()
        assertTrue(engine.submit(request(1, hasInk = false)) { _, _ -> events += "answer" })
        workers.advanceTimeBy(ANALYSIS_MS)
        pump()
        assertEquals("no ink", (engine.status.value as EngineStatus.Failed).error.message)
        assertEquals(listOf("ready easy 1", "error no ink"), events)
        assertEquals(0, alive)
        assertFalse(engine.submit(request(2)) { _, _ -> events += "answer" })
        start()
        pump()
        assertTrue(engine.status.value is EngineStatus.Ready)
    }

    @Test
    fun ownerCanRejectTheEngine() = runTest {
        start()
        pump()
        assertTrue(engine.submit(request(1)) { _, _ -> events += "late answer" })
        engine.fail(IllegalStateException("missing prompt"))
        workers.advanceTimeBy(ANALYSIS_MS)
        pump()
        assertTrue(engine.status.value is EngineStatus.Failed)
        assertEquals(listOf("ready easy 1", "error missing prompt"), events)
        assertEquals(0, alive)
    }

    @Test
    fun answersReachOnlyTheirRequester() = runTest {
        start()
        pump()
        val first = mutableListOf<String>()
        val second = mutableListOf<String>()
        assertTrue(engine.submit(request(1)) { _, result -> first += result.predictions.single().label })
        assertFalse(engine.submit(request(2)) { _, result -> second += result.predictions.single().label })
        workers.advanceTimeBy(ANALYSIS_MS)
        pump()
        assertTrue(engine.submit(request(3)) { _, result -> second += result.predictions.single().label })
        workers.advanceTimeBy(ANALYSIS_MS)
        pump()
        assertEquals(listOf("revision 1"), first)
        assertEquals(listOf("revision 3"), second)
    }

    @Test
    fun readyEngineTakesADrawingAtOnce() = runTest {
        var isTaken = false
        // Hears about the status within the change itself, like a view model on Android's main thread.
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            engine.status.collect { status ->
                if (status is EngineStatus.Ready) isTaken = engine.submit(request(1)) { _, _ -> }
            }
        }
        start()
        pump()
        assertTrue(isTaken)
    }

    private companion object {
        const val ANALYSIS_MS = 500L

        // Every hop between the two threads needs one more turn.
        const val PUMPS = 6
    }
}
