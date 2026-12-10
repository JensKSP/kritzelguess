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
import de.koehlerspeyer.games.kritzelguess.ml.WritingDetection
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class GamePauseTest {
    private val drawing = GameState(route = AppRoute.Game, phase = GamePhase.Drawing, isPaused = false)

    @Test
    fun clockRunsOnlyInFront() {
        val resumed = ClockHolds(isActivityResumed = true)
        assertTrue(isClockAllowed(drawing, resumed))
        assertFalse(isClockAllowed(drawing, ClockHolds()))
        assertFalse(isClockAllowed(drawing, resumed.copy(isMenuOpen = true)))
        assertFalse(isClockAllowed(drawing.copy(isResumeHeld = true), resumed))
        assertFalse(isClockAllowed(drawing.copy(isLoading = true), resumed))
        assertFalse(isClockAllowed(drawing.copy(error = "failed"), resumed))
        // A shared nearby round keeps its common deadline; local menus and the background do not stop it.
        val shared = drawing.copy(isNetworkGame = true, startedAtMillis = 0)
        assertTrue(isClockAllowed(shared, ClockHolds(isMenuOpen = true)))
    }

    @Test
    fun onlyRunningLocalClockHeld() {
        assertTrue(holdOnLeave(drawing).isResumeHeld)
        assertFalse(holdOnLeave(drawing.copy(isPaused = true)).isResumeHeld)
        assertFalse(holdOnLeave(drawing.copy(phase = GamePhase.WaitingToDraw)).isResumeHeld)
        assertFalse(holdOnLeave(drawing.copy(phase = GamePhase.Recognized)).isResumeHeld)
        assertFalse(holdOnLeave(drawing.copy(isNetworkGame = true)).isResumeHeld)
        assertFalse(holdOnLeave(drawing.copy(route = AppRoute.Home)).isResumeHeld)
    }

    @Test
    fun endGameMenuStopsClock() = withDrawingRound { vm ->
        vm.setMenuOpen(true)
        val paused = vm.state.value.elapsedMilliseconds
        assertTrue(vm.state.value.isPaused)
        advanceTimeBy(3000)
        runCurrent()
        assertEquals(paused, vm.state.value.elapsedMilliseconds)
        vm.setMenuOpen(false)
        assertFalse(vm.state.value.isPaused)
        advanceTimeBy(1000)
        runCurrent()
        assertTrue(vm.state.value.elapsedMilliseconds > paused)
    }

    @Test
    fun returnWaitsForResume() = withDrawingRound { vm ->
        vm.setResumed(false)
        val paused = vm.state.value.elapsedMilliseconds
        assertTrue(vm.state.value.isResumeHeld)
        vm.setResumed(true)
        advanceTimeBy(3000)
        runCurrent()
        assertTrue(vm.state.value.isPaused)
        assertFalse(vm.state.value.isDrawingEnabled)
        assertEquals(paused, vm.state.value.elapsedMilliseconds)
        vm.continueRound()
        assertFalse(vm.state.value.isResumeHeld)
        assertTrue(vm.state.value.isDrawingEnabled)
        advanceTimeBy(1000)
        runCurrent()
        assertTrue(vm.state.value.elapsedMilliseconds > paused)
    }

    @Test
    fun endingGameClearsHolds() = withDrawingRound { vm ->
        vm.setResumed(false)
        vm.setResumed(true)
        vm.setMenuOpen(true)
        vm.home()
        assertFalse(vm.state.value.isResumeHeld)
        vm.playAgain()
        runCurrent()
        vm.startRound()
        assertTrue(vm.state.value.isDrawingEnabled)
    }

    private fun withDrawingRound(block: suspend TestScope.(GameViewModel) -> Unit) = runTest {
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
                        AnalysisResult(emptyList(), WritingDetection.Unavailable)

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
            advanceTimeBy(1000)
            runCurrent()
            assertTrue(vm.state.value.isDrawingEnabled)
            block(vm)
        } finally {
            store.clear()
            runCurrent()
            Dispatchers.resetMain()
        }
    }
}
