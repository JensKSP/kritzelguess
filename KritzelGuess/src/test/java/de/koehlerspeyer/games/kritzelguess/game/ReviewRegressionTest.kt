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
import de.koehlerspeyer.games.kritzelguess.ml.Prediction
import de.koehlerspeyer.games.kritzelguess.ml.WritingDetection
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ReviewRegressionTest {
    @Test
    fun fingerLiftCannotRepeatGuess() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        Dispatchers.setMain(dispatcher)
        val store = ViewModelStore()
        try {
            // InferenceCoordinator owns this engine until the ViewModelStore is cleared.
            @Suppress("MissingUseCall")
            val engine =
                object : AnalysisEngine {
                    override val info = ClassifierInfo(LabelCatalog.parse("cat"), false)

                    override suspend fun analyze(request: AnalysisRequest) =
                        AnalysisResult(listOf(Prediction("dog", .9f)), WritingDetection.Unavailable)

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
            val inkBefore = vm.document.snapshot().strokes
            vm.finish()
            assertEquals(inkBefore, vm.document.snapshot().strokes)
            advanceTimeBy(3100)
            runCurrent()
            assertEquals("Unchanged ink must not produce a repeated guess", 1, vm.state.value.guessAttempts)
        } finally {
            store.clear()
            runCurrent()
            Dispatchers.resetMain()
        }
    }

    @Test
    fun retryExcludesLoadingTime() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        Dispatchers.setMain(dispatcher)
        val store = ViewModelStore()
        var now = 0L
        var loads = 0
        try {
            val vm =
                GameViewModel(
                    config = GameConfig(),
                    clock = MonotonicClock { now },
                    createEngine = { _, _ ->
                        loads++
                        if (loads == 2) now += 5000
                        // The coordinator owns this factory result.
                        @Suppress("MissingUseCall")
                        object : AnalysisEngine {
                            override val info = ClassifierInfo(LabelCatalog.parse("cat"), false)

                            override suspend fun analyze(request: AnalysisRequest): AnalysisResult {
                                if (loads == 1) error("Inference failed")
                                return AnalysisResult(emptyList(), WritingDetection.Unavailable)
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
            vm.begin(100f, 100f)
            vm.finish()
            now = 100
            advanceTimeBy(100)
            runCurrent()
            assertNotNull(vm.state.value.error)
            val elapsedBeforeRetry = vm.state.value.elapsedMilliseconds
            vm.retry()
            runCurrent()
            advanceTimeBy(100)
            runCurrent()
            assertNull(vm.state.value.error)
            assertEquals(
                "Loading must not consume the drawing budget",
                elapsedBeforeRetry,
                vm.state.value.elapsedMilliseconds,
            )
        } finally {
            store.clear()
            runCurrent()
            Dispatchers.resetMain()
        }
    }
}
