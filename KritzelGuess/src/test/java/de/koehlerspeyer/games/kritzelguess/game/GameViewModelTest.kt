/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.game

import androidx.lifecycle.ViewModelStore
import de.koehlerspeyer.games.kritzelguess.data.LabelCatalog
import de.koehlerspeyer.games.kritzelguess.ml.AnalysisEngine
import de.koehlerspeyer.games.kritzelguess.ml.AnalysisRequest
import de.koehlerspeyer.games.kritzelguess.ml.AnalysisResult
import de.koehlerspeyer.games.kritzelguess.ml.ClassifierInfo
import de.koehlerspeyer.games.kritzelguess.ml.DrawingDifficulty
import de.koehlerspeyer.games.kritzelguess.ml.Prediction
import de.koehlerspeyer.games.kritzelguess.ml.WritingDetection
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestCoroutineScheduler
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class GameViewModelTest {
    @Test
    fun scoreDecreasesWithoutInk() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        Dispatchers.setMain(dispatcher)
        val store = ViewModelStore()
        try {
            var calls = 0
            // InferenceCoordinator owns this engine until the ViewModelStore is cleared.
            @Suppress("MissingUseCall")
            val engine =
                object : AnalysisEngine {
                    override val info = ClassifierInfo(LabelCatalog.parse("cat"), false)

                    override suspend fun analyze(request: AnalysisRequest): AnalysisResult {
                        calls++
                        return AnalysisResult(listOf(Prediction("dog", .9f)), WritingDetection.Unavailable)
                    }

                    override fun close() = Unit
                }
            val vm =
                GameViewModel(
                    config = GameConfig(),
                    clock = MonotonicClock { testScheduler.currentTime },
                    createEngine = { _, _ -> engine },
                    workerDispatcherFactory = { dispatcher },
                )
            store.put("game", vm)
            vm.setGameMode(GameMode.DIFFICULT)
            runCurrent()
            vm.setResumed(true)
            vm.playAgain()
            vm.startRound()
            vm.begin(100f, 100f)
            vm.point(200f, 200f)
            advanceTimeBy(5100)
            runCurrent()
            assertEquals(1, vm.state.value.guessAttempts)
            val before = vm.document.snapshot()
            vm.finish()
            assertEquals(before, vm.document.snapshot())
            advanceTimeBy(3100)
            runCurrent()
            assertEquals(1, calls)
            assertEquals(1, vm.state.value.guessAttempts)
            assertEquals(1453, vm.state.value.remainingScore)
            // Actual new ink remains eligible after a completed stroke.
            vm.begin(300f, 300f)
            vm.finish()
            advanceTimeBy(300)
            runCurrent()
            assertEquals(2, calls)
            // Repeated labels are suppressed, while time continues to reduce points.
            assertEquals(1, vm.state.value.guessAttempts)
            assertEquals(1433, vm.state.value.remainingScore)
        } finally {
            store.clear()
            runCurrent()
            Dispatchers.resetMain()
        }
    }

    @Test
    fun retryUsesLatestLifecycle() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        Dispatchers.setMain(dispatcher)
        try {
            for (lifecycle in listOf("foreground", "background", "backgroundThenForeground")) {
                val store = ViewModelStore()
                val workerScheduler = TestCoroutineScheduler()
                val worker = StandardTestDispatcher(workerScheduler)
                fun pumpWorker() {
                    workerScheduler.runCurrent()
                    runCurrent()
                    workerScheduler.runCurrent()
                    runCurrent()
                }
                var loads = 0
                try {
                    val vm =
                        GameViewModel(
                            config = GameConfig(),
                            clock = MonotonicClock { testScheduler.currentTime },
                            createEngine = { _, _ ->
                                val isAnalysisFailure = ++loads == 1
                                // The coordinator owns this factory result.
                                @Suppress("MissingUseCall")
                                object : AnalysisEngine {
                                    override val info = ClassifierInfo(LabelCatalog.parse("cat"), false)

                                    override suspend fun analyze(request: AnalysisRequest): AnalysisResult {
                                        if (isAnalysisFailure) error("Inference failed")
                                        return AnalysisResult(emptyList(), WritingDetection.Unavailable)
                                    }

                                    override fun close() = Unit
                                }
                            },
                            workerDispatcherFactory = { worker },
                        )
                    store.put("game", vm)
                    vm.setGameMode(GameMode.DIFFICULT)
                    pumpWorker()
                    vm.setResumed(true)
                    vm.playAgain()
                    vm.startRound()
                    vm.begin(100f, 100f)
                    vm.finish()
                    advanceTimeBy(100)
                    runCurrent()
                    pumpWorker()
                    assertNotNull(vm.state.value.error)
                    val elapsed = vm.state.value.elapsedMilliseconds
                    vm.retry()
                    if (lifecycle != "foreground") vm.setResumed(false)
                    if (lifecycle == "backgroundThenForeground") vm.setResumed(true)
                    // Hold the worker to simulate a slow model reload while UI ticks continue.
                    advanceTimeBy(5000)
                    runCurrent()
                    assertReloadPending(vm, elapsed)
                    pumpWorker()
                    verifyRetryResumed(
                        vm = vm,
                        lifecycle = lifecycle,
                        elapsed = elapsed,
                        pumpWorker = ::pumpWorker,
                    )
                } finally {
                    store.clear()
                    pumpWorker()
                }
            }
        } finally {
            Dispatchers.resetMain()
        }
    }

    private fun assertReloadPending(vm: GameViewModel, elapsed: Long) {
        assertTrue(vm.state.value.isLoading)
        assertTrue(vm.state.value.isPaused)
        assertFalse(vm.state.value.isDrawingEnabled)
        assertEquals(elapsed, vm.state.value.elapsedMilliseconds)
    }

    private fun TestScope.verifyRetryResumed(
        vm: GameViewModel,
        lifecycle: String,
        elapsed: Long,
        pumpWorker: () -> Unit,
    ) {
        assertFalse(vm.state.value.isLoading)
        assertNull(vm.state.value.error)
        assertEquals(lifecycle == "background", vm.state.value.isPaused)
        assertEquals(elapsed, vm.state.value.elapsedMilliseconds)
        if (lifecycle == "background") {
            advanceTimeBy(5000)
            runCurrent()
            assertEquals(elapsed, vm.state.value.elapsedMilliseconds)
            vm.setResumed(true)
        }
        assertTrue(vm.state.value.isDrawingEnabled)
        advanceTimeBy(1000)
        runCurrent()
        pumpWorker()
        assertEquals(elapsed + 1000, vm.state.value.elapsedMilliseconds)
        assertEquals(vm.state.value.roundDurationMs - elapsed - 1000, vm.state.value.roundTimeLeftMs)
    }

    private class FakeEngine(
        private val delayMs: Long = 500,
        private val writing: WritingDetection = WritingDetection.Unavailable,
    ) : AnalysisEngine {
        override val info = ClassifierInfo(LabelCatalog.parse("cat"), true)
        var calls = 0
        var isRunning = false
        var isClosed = false

        override suspend fun analyze(request: AnalysisRequest): AnalysisResult {
            assertFalse(isRunning)
            isRunning = true
            calls++
            delay(delayMs)
            isRunning = false
            return AnalysisResult(listOf(Prediction("cat", .85f)), writing)
        }

        override fun close() {
            assertFalse(isRunning)
            isClosed = true
        }
    }

    @Test
    fun modelsRememberTiming() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        Dispatchers.setMain(dispatcher)
        val store = ViewModelStore()
        try {
            val vm =
                GameViewModel(
                    config = GameConfig(),
                    clock = MonotonicClock { testScheduler.currentTime },
                    createEngine = { _, _ ->
                        // The coordinator owns this factory result.
                        @Suppress("MissingUseCall") FakeEngine()
                    },
                    workerDispatcherFactory = { dispatcher },
                )
            store.put("game", vm)
            runCurrent()
            assertEquals(GameMode.INCREASING, vm.state.value.gameMode)
            assertEquals(DrawingDifficulty.EASY, vm.state.value.selectedModel)
            assertEquals(3000L, vm.state.value.firstGuessDelayMs)
            assertEquals(60_000L, vm.state.value.roundDurationMs)
            vm.setModel(DrawingDifficulty.EASY)
            runCurrent()
            assertEquals(3000L, vm.state.value.firstGuessDelayMs)
            assertEquals(3000L, vm.state.value.guessIntervalMs)
            assertEquals(60_000L, vm.state.value.roundDurationMs)
            vm.setRoundDuration(45_000)
            vm.setModel(DrawingDifficulty.HARD)
            runCurrent()
            assertEquals(5000L, vm.state.value.firstGuessDelayMs)
            assertEquals(3000L, vm.state.value.guessIntervalMs)
            assertEquals(30_000L, vm.state.value.roundDurationMs)
            vm.setModel(DrawingDifficulty.EASY)
            runCurrent()
            assertEquals(3000L, vm.state.value.firstGuessDelayMs)
            assertEquals(3000L, vm.state.value.guessIntervalMs)
            assertEquals(45_000L, vm.state.value.roundDurationMs)
        } finally {
            store.clear()
            runCurrent()
            Dispatchers.resetMain()
        }
    }

    @Test
    fun continuousDrawingRecognized() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        Dispatchers.setMain(dispatcher)
        val store = ViewModelStore()
        try {
            // InferenceCoordinator owns this engine until the ViewModelStore is cleared.
            @Suppress("MissingUseCall") val engine = FakeEngine()
            val vm =
                GameViewModel(
                    config = GameConfig(firstGuessDelayMs = 0),
                    clock = MonotonicClock { testScheduler.currentTime },
                    createEngine = { _, _ -> engine },
                    workerDispatcherFactory = { dispatcher },
                )
            store.put("game", vm)
            vm.setGameMode(GameMode.DIFFICULT)
            runCurrent()
            vm.setResumed(true)
            vm.playAgain()
            vm.startRound()
            vm.begin(10f, 10f)
            repeat(11) { pointIndex ->
                advanceTimeBy(50)
                runCurrent()
                vm.point(x = 20f + pointIndex, y = 20f)
            }
            assertEquals(GamePhase.Recognized, vm.state.value.phase)
            assertEquals(550L, vm.state.value.elapsedMilliseconds)
            assertEquals(1963, vm.state.value.totalScore)
            assertEquals(1, engine.calls)
            assertTrue(vm.state.value.isWritingUnavailable)
        } finally {
            store.clear()
            advanceTimeBy(1000)
            runCurrent()
            Dispatchers.resetMain()
        }
    }

    @Test
    fun finalStrokeAndResume() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        Dispatchers.setMain(dispatcher)
        val store = ViewModelStore()
        try {
            var calls = 0
            // InferenceCoordinator owns this engine until the ViewModelStore is cleared.
            @Suppress("MissingUseCall")
            val engine =
                object : AnalysisEngine {
                    override val info = ClassifierInfo(LabelCatalog.parse("cat"), true)

                    override suspend fun analyze(request: AnalysisRequest): AnalysisResult {
                        calls++
                        return AnalysisResult(emptyList(), WritingDetection.Unavailable)
                    }

                    override fun close() = Unit
                }
            val vm =
                GameViewModel(
                    config = GameConfig(firstGuessDelayMs = 0),
                    clock = MonotonicClock { testScheduler.currentTime },
                    createEngine = { _, _ -> engine },
                    workerDispatcherFactory = { dispatcher },
                )
            store.put("game", vm)
            vm.setGameMode(GameMode.DIFFICULT)
            runCurrent()
            vm.setResumed(true)
            vm.playAgain()
            vm.startRound()
            vm.begin(1f, 1f)
            vm.finish()
            advanceTimeBy(1000)
            runCurrent()
            assertEquals(1, calls)
            vm.setResumed(false)
            advanceTimeBy(1000)
            runCurrent()
            assertEquals(1, calls)
            vm.setResumed(true)
            vm.continueRound()
            advanceTimeBy(200)
            runCurrent()
            assertEquals(2, calls)
            vm.clear()
            advanceTimeBy(1000)
            runCurrent()
            assertEquals(2, calls)
            assertTrue(vm.state.value.guesses.isEmpty())
        } finally {
            store.clear()
            runCurrent()
            Dispatchers.resetMain()
        }
    }

    @Test
    fun writingAndReplayTokens() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        Dispatchers.setMain(dispatcher)
        val store = ViewModelStore()
        try {
            // InferenceCoordinator owns this engine until the ViewModelStore is cleared.
            @Suppress("MissingUseCall") val engine = FakeEngine(100, WritingDetection.Detected)
            val vm =
                GameViewModel(
                    config = GameConfig(rounds = 1, firstGuessDelayMs = 0),
                    clock = MonotonicClock { testScheduler.currentTime },
                    createEngine = { _, _ -> engine },
                    workerDispatcherFactory = { dispatcher },
                )
            store.put("game", vm)
            vm.setGameMode(GameMode.DIFFICULT)
            runCurrent()
            vm.setResumed(true)
            vm.playAgain()
            vm.startRound()
            val original = vm.state.value.token
            vm.begin(1f, 1f)
            vm.finish()
            advanceTimeBy(200)
            runCurrent()
            assertEquals(GamePhase.CheatingDetected, vm.state.value.phase)
            assertEquals(0, vm.state.value.totalScore)
            assertEquals(1, vm.state.value.roundResults.size)
            vm.nextRound()
            vm.playAgain()
            assertTrue(vm.state.value.sessionId > original.sessionId)
            assertTrue(vm.document.isEmpty)
            assertTrue(vm.state.value.roundResults.isEmpty())
        } finally {
            store.clear()
            runCurrent()
            Dispatchers.resetMain()
        }
    }

    @Test
    fun retryPreservesRealSession() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        Dispatchers.setMain(dispatcher)
        val store = ViewModelStore()
        try {
            val modes = mutableListOf<InferenceMode>()
            var loads = 0
            val vm =
                GameViewModel(
                    config = GameConfig(inferenceMode = InferenceMode.REAL, firstGuessDelayMs = 0),
                    clock = MonotonicClock { testScheduler.currentTime },
                    createEngine = { mode, _ ->
                        modes.add(mode)
                        loads++
                        // The coordinator owns this factory result.
                        @Suppress("MissingUseCall")
                        object : AnalysisEngine {
                            override val info = ClassifierInfo(LabelCatalog.parse("cat"), false)

                            override suspend fun analyze(request: AnalysisRequest): AnalysisResult {
                                if (loads == 1) error("Failed inference")
                                return AnalysisResult(listOf(Prediction("cat", .9f)), WritingDetection.Unavailable)
                            }

                            override fun close() = Unit
                        }
                    },
                    workerDispatcherFactory = { dispatcher },
                )
            store.put("game", vm)
            vm.setGameMode(GameMode.DIFFICULT)
            runCurrent()
            vm.setResumed(true)
            vm.playAgain()
            vm.startRound()
            val session = vm.state.value.sessionId
            vm.begin(1f, 1f)
            vm.finish()
            advanceTimeBy(100)
            runCurrent()
            assertEquals("Failed inference", vm.state.value.error)
            assertFalse(vm.state.value.isDemoAllowed)
            vm.retry()
            runCurrent()
            advanceTimeBy(100)
            runCurrent()
            assertEquals(GamePhase.Recognized, vm.state.value.phase)
            assertEquals(session, vm.state.value.sessionId)
            assertEquals(listOf(InferenceMode.REAL, InferenceMode.REAL), modes)
        } finally {
            store.clear()
            runCurrent()
            Dispatchers.resetMain()
        }
    }
}
