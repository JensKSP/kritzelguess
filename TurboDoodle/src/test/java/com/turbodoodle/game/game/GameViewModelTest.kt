/*
 * Copyright (c) 2026 Jens Köhler <jens+turbodoodle@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package com.turbodoodle.game.game

import androidx.lifecycle.ViewModelStore
import com.turbodoodle.game.data.LabelCatalog
import com.turbodoodle.game.ml.*
import kotlinx.coroutines.*
import kotlinx.coroutines.test.*
import org.junit.Assert.*
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class GameViewModelTest {
    @Test
    fun liftingFingerWithoutNewInkDoesNotChargeAgain() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        Dispatchers.setMain(dispatcher)
        val store = ViewModelStore()
        try {
            var calls = 0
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
                    GameConfig(),
                    MonotonicClock { testScheduler.currentTime },
                    { _, _ -> engine },
                    { dispatcher },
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
            assertEquals(1950, vm.state.value.remainingScore)
            // Actual new ink remains eligible after a completed stroke.
            vm.begin(300f, 300f)
            vm.finish()
            advanceTimeBy(300)
            runCurrent()
            assertEquals(2, calls)
            // The new ink is analyzed, but the already-published label is not charged twice.
            assertEquals(1, vm.state.value.guessAttempts)
            assertEquals(1950, vm.state.value.remainingScore)
        } finally {
            store.clear()
            runCurrent()
            Dispatchers.resetMain()
        }
    }

    @Test
    fun retryExcludesLoadingAndUsesLatestLifecycleState() = runTest {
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
                            GameConfig(),
                            MonotonicClock { testScheduler.currentTime },
                            { _, _ ->
                                val failAnalysis = ++loads == 1
                                object : AnalysisEngine {
                                    override val info = ClassifierInfo(LabelCatalog.parse("cat"), false)

                                    override suspend fun analyze(request: AnalysisRequest): AnalysisResult {
                                        if (failAnalysis) error("Inference failed")
                                        return AnalysisResult(emptyList(), WritingDetection.Unavailable)
                                    }

                                    override fun close() = Unit
                                }
                            },
                            { worker },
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
                    assertTrue(vm.state.value.loading)
                    assertTrue(vm.state.value.paused)
                    assertFalse(vm.state.value.drawingEnabled)
                    assertEquals(elapsed, vm.state.value.elapsedMilliseconds)
                    pumpWorker()
                    assertFalse(vm.state.value.loading)
                    assertNull(vm.state.value.error)
                    assertEquals(lifecycle == "background", vm.state.value.paused)
                    assertEquals(elapsed, vm.state.value.elapsedMilliseconds)
                    if (lifecycle == "background") {
                        advanceTimeBy(5000)
                        runCurrent()
                        assertEquals(elapsed, vm.state.value.elapsedMilliseconds)
                        vm.setResumed(true)
                    }
                    assertTrue(vm.state.value.drawingEnabled)
                    advanceTimeBy(1000)
                    runCurrent()
                    pumpWorker()
                    assertEquals(elapsed + 1000, vm.state.value.elapsedMilliseconds)
                    assertEquals(vm.state.value.roundDurationMs - elapsed - 1000, vm.state.value.roundTimeLeftMs)
                } finally {
                    store.clear()
                    pumpWorker()
                }
            }
        } finally {
            Dispatchers.resetMain()
        }
    }

    private class FakeEngine(
        private val delayMs: Long = 500,
        private val writing: WritingDetection = WritingDetection.Unavailable,
    ) : AnalysisEngine {
        override val info = ClassifierInfo(LabelCatalog.parse("cat"), true)
        var calls = 0
        var running = false
        var closed = false

        override suspend fun analyze(request: AnalysisRequest): AnalysisResult {
            assertFalse(running)
            running = true
            calls++
            delay(delayMs)
            running = false
            return AnalysisResult(listOf(Prediction("cat", .85f)), writing)
        }

        override fun close() {
            assertFalse(running)
            closed = true
        }
    }

    @Test
    fun modelSelectionSwapsAndRemembersItsTimingProfile() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        Dispatchers.setMain(dispatcher)
        val store = ViewModelStore()
        try {
            val vm =
                GameViewModel(
                    GameConfig(),
                    MonotonicClock { testScheduler.currentTime },
                    { _, _ -> FakeEngine() },
                    { dispatcher },
                )
            store.put("game", vm)
            runCurrent()
            assertEquals(GameMode.INCREASING, vm.state.value.gameMode)
            assertEquals(DoodleModel.QUICK_DRAW_100, vm.state.value.selectedModel)
            assertEquals(3000L, vm.state.value.firstGuessDelayMs)
            assertEquals(30000L, vm.state.value.roundDurationMs)
            vm.setModel(DoodleModel.QUICK_DRAW_100)
            runCurrent()
            assertEquals(3000L, vm.state.value.firstGuessDelayMs)
            assertEquals(3000L, vm.state.value.guessIntervalMs)
            assertEquals(30000L, vm.state.value.roundDurationMs)
            vm.setGuessTiming(4000, 5000)
            vm.setRoundDuration(45000)
            vm.setModel(DoodleModel.QUICK_DRAW_345)
            runCurrent()
            assertEquals(5000L, vm.state.value.firstGuessDelayMs)
            assertEquals(3000L, vm.state.value.guessIntervalMs)
            assertEquals(60000L, vm.state.value.roundDurationMs)
            vm.setModel(DoodleModel.QUICK_DRAW_100)
            runCurrent()
            assertEquals(4000L, vm.state.value.firstGuessDelayMs)
            assertEquals(5000L, vm.state.value.guessIntervalMs)
            assertEquals(45000L, vm.state.value.roundDurationMs)
        } finally {
            store.clear()
            runCurrent()
            Dispatchers.resetMain()
        }
    }

    @Test
    fun continuousDrawingDoesNotStarveRecognitionAndTimeDoesNotReduceScore() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        Dispatchers.setMain(dispatcher)
        val store = ViewModelStore()
        try {
            val engine = FakeEngine()
            val vm =
                GameViewModel(
                    GameConfig(firstGuessDelayMs = 0),
                    MonotonicClock { testScheduler.currentTime },
                    { _, _ -> engine },
                    { dispatcher },
                )
            store.put("game", vm)
            vm.setGameMode(GameMode.DIFFICULT)
            runCurrent()
            vm.setResumed(true)
            vm.playAgain()
            vm.startRound()
            vm.begin(10f, 10f)
            repeat(11) {
                advanceTimeBy(50)
                runCurrent()
                vm.point(20f + it, 20f)
            }
            assertEquals(GamePhase.Recognized, vm.state.value.phase)
            assertEquals(550L, vm.state.value.elapsedMilliseconds)
            assertEquals(2000, vm.state.value.totalScore)
            assertEquals(1, engine.calls)
            assertTrue(vm.state.value.writingUnavailable)
        } finally {
            store.clear()
            advanceTimeBy(1000)
            runCurrent()
            Dispatchers.resetMain()
        }
    }

    @Test
    fun finalStrokeAnalyzedOnceAndResumeReanalyzesUnchangedInk() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        Dispatchers.setMain(dispatcher)
        val store = ViewModelStore()
        try {
            var calls = 0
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
                    GameConfig(firstGuessDelayMs = 0),
                    MonotonicClock { testScheduler.currentTime },
                    { _, _ -> engine },
                    { dispatcher },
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
    fun writingOutcomeAndFreshReplayTokens() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        Dispatchers.setMain(dispatcher)
        val store = ViewModelStore()
        try {
            val engine = FakeEngine(100, WritingDetection.Detected)
            val vm =
                GameViewModel(
                    GameConfig(rounds = 1, firstGuessDelayMs = 0),
                    MonotonicClock { testScheduler.currentTime },
                    { _, _ -> engine },
                    { dispatcher },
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
    fun runtimeFailureRetryPreservesSessionAndDoesNotSwitchToDemo() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        Dispatchers.setMain(dispatcher)
        val store = ViewModelStore()
        try {
            val modes = mutableListOf<InferenceMode>()
            var loads = 0
            val vm =
                GameViewModel(
                    GameConfig(inferenceMode = InferenceMode.REAL, firstGuessDelayMs = 0),
                    MonotonicClock { testScheduler.currentTime },
                    { mode, _ ->
                        modes.add(mode)
                        loads++
                        object : AnalysisEngine {
                            override val info = ClassifierInfo(LabelCatalog.parse("cat"), false)

                            override suspend fun analyze(request: AnalysisRequest): AnalysisResult {
                                if (loads == 1) error("Failed inference")
                                return AnalysisResult(listOf(Prediction("cat", .9f)), WritingDetection.Unavailable)
                            }

                            override fun close() = Unit
                        }
                    },
                    { dispatcher },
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
            assertFalse(vm.state.value.allowDemo)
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
