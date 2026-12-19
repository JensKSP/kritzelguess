/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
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
import de.koehlerspeyer.games.kritzelguess.ml.EngineStatus
import de.koehlerspeyer.games.kritzelguess.ml.Prediction
import de.koehlerspeyer.games.kritzelguess.ml.WritingDetection
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/** The picture journey borrows the game's engine without moving the game from where it was. */
@OptIn(ExperimentalCoroutinesApi::class)
class RequireEngineTest {
    private val dispatcher: TestDispatcher = StandardTestDispatcher()
    private val store = ViewModelStore()
    private val loads = mutableListOf<Pair<InferenceMode, DrawingDifficulty>>()
    private var isModelBroken = false
    private var isAnalysisBroken = false

    /** Each difficulty has one prompt, so a game shows which engine it got. */
    private inner class FakeEngine(mode: InferenceMode, difficulty: DrawingDifficulty) : AnalysisEngine {
        override val info = ClassifierInfo(LabelCatalog.parse(difficulty.name.lowercase()), mode == InferenceMode.MOCK)

        override suspend fun analyze(request: AnalysisRequest): AnalysisResult {
            if (isAnalysisBroken) error("broken analysis")
            return AnalysisResult(listOf(Prediction("rabbit", .9f)), WritingDetection.Unavailable)
        }

        override fun close() = Unit
    }

    private fun gameTest(body: TestScope.(GameViewModel) -> Unit) = runTest { withGame(body) }

    private fun TestScope.withGame(body: TestScope.(GameViewModel) -> Unit) {
        try {
            body(createGame())
        } finally {
            // The game clock never ends by itself, so runTest would wait for it forever.
            store.clear()
            runCurrent()
        }
    }

    // The recognition engine owns every fake engine and closes it after stop.
    @Suppress("MissingUseCall")
    private fun TestScope.createGame(): GameViewModel =
        GameViewModel(
                config = GameConfig(),
                clock = MonotonicClock { testScheduler.currentTime },
                createEngine = { mode, difficulty ->
                    loads += mode to difficulty
                    if (isModelBroken && mode != InferenceMode.MOCK) error("broken model")
                    FakeEngine(mode, difficulty)
                },
                workerDispatcherFactory = { dispatcher },
            )
            .also { game ->
                store.put("game", game)
                game.setResumed(true)
            }

    private fun GameViewModel.assertEasyGameStarts() {
        playAgain(mode = GameMode.EASY)
        assertEquals(AppRoute.Game, state.value.route)
        assertEquals("easy", state.value.target)
        startRound()
        assertTrue(state.value.isDrawingEnabled)
    }

    @Before
    fun setMain() {
        Dispatchers.setMain(dispatcher)
    }

    @After
    fun resetMain() {
        Dispatchers.resetMain()
    }

    @Test
    fun stoppedEngineStarts() = gameTest { vm ->
        runCurrent()
        vm.assertEasyGameStarts()
        vm.home()
        assertEquals(EngineStatus.Stopped, vm.recognizer.status.value)
        vm.requireEngine()
        assertEquals(EngineStatus.Loading, vm.recognizer.status.value)
        runCurrent()
        assertTrue(vm.recognizer.status.value is EngineStatus.Ready)
        assertEquals(AppRoute.Home, vm.state.value.route)
        assertFalse(vm.state.value.isLoading)
        assertFalse(vm.state.value.isPaused)
        // Play uses the engine that the journey loaded.
        vm.assertEasyGameStarts()
        assertEquals(2, loads.size)
    }

    @Test
    fun loadingAndReadyEnginesStay() = gameTest { vm ->
        vm.requireEngine()
        runCurrent()
        val ready = vm.recognizer.status.value
        val resting = vm.state.value
        assertTrue(ready is EngineStatus.Ready)
        vm.requireEngine()
        runCurrent()
        assertEquals(ready, vm.recognizer.status.value)
        assertEquals(resting, vm.state.value)
        assertEquals(1, loads.size)
        // A difficulty change after the journey loads that engine, as it always did.
        vm.setGameMode(GameMode.DIFFICULT)
        runCurrent()
        assertEquals(DrawingDifficulty.HARD, loads.last().second)
        assertEquals("hard", vm.catalog?.run { ids.single() })
    }

    @Test
    fun failedEngineTriesAgain() = gameTest { vm ->
        isModelBroken = true
        runCurrent()
        assertNotNull(vm.state.value.error)
        vm.requireEngine()
        assertNull(vm.state.value.error)
        assertEquals(EngineStatus.Loading, vm.recognizer.status.value)
        runCurrent()
        // Still broken: Home offers the same choices as after any other failure there.
        assertTrue(vm.recognizer.status.value is EngineStatus.Failed)
        assertEquals("broken model", vm.state.value.error)
        assertTrue(vm.state.value.isDemoAllowed)
        isModelBroken = false
        vm.requireEngine()
        runCurrent()
        assertTrue(vm.recognizer.status.value is EngineStatus.Ready)
        assertNull(vm.state.value.error)
        assertFalse(vm.state.value.isPaused)
        assertEquals(AppRoute.Home, vm.state.value.route)
        vm.assertEasyGameStarts()
    }

    /** An analysis of the journey's paper can break the engine as well. Home's Retry still repairs it for Play. */
    @Test
    fun journeyFailureIsRepairable() = gameTest { vm ->
        runCurrent()
        isAnalysisBroken = true
        val paper = DrawingSession(vm.recognizer, vm.config)
        paper.document.begin(x = 1f, y = 1f, time = 0)
        var answers = 0
        paper.sample(GameState(phase = GamePhase.Drawing, isPaused = false), testScheduler.currentTime) { _, _ ->
            answers++
        }
        runCurrent()
        assertEquals(0, answers)
        assertTrue(vm.recognizer.status.value is EngineStatus.Failed)
        assertEquals("broken analysis", vm.state.value.error)
        assertEquals(AppRoute.Home, vm.state.value.route)
        isAnalysisBroken = false
        vm.retry()
        runCurrent()
        assertTrue(vm.recognizer.status.value is EngineStatus.Ready)
        vm.assertEasyGameStarts()
    }

    @Test
    fun journeyReplacesTheDemo() = gameTest { vm ->
        isModelBroken = true
        runCurrent()
        vm.continueInDemo()
        runCurrent()
        assertTrue(vm.state.value.isDemo)
        assertTrue((vm.recognizer.status.value as EngineStatus.Ready).info.isDemo)
        vm.requireEngine()
        runCurrent()
        assertTrue(vm.recognizer.status.value is EngineStatus.Failed)
        // The demo remains available for Play.
        vm.continueInDemo()
        runCurrent()
        vm.assertEasyGameStarts()
        assertTrue(vm.state.value.isDemo)
        assertEquals(
            listOf(InferenceMode.AUTO, InferenceMode.MOCK, InferenceMode.AUTO, InferenceMode.MOCK),
            loads.map { it.first },
        )
    }

    @Test
    fun waitingStartGivesWay() = gameTest { vm ->
        runCurrent()
        vm.playAgain(mode = GameMode.DIFFICULT)
        vm.requireEngine()
        runCurrent()
        assertEquals(AppRoute.Home, vm.state.value.route)
        // The engine again has the prompts of the difficulty that Home shows.
        assertEquals(DrawingDifficulty.EASY, vm.state.value.selectedModel)
        assertEquals("easy", vm.catalog?.run { ids.single() })
        vm.assertEasyGameStarts()
    }

    // The journey's view model reacts within the status change, while the game is still handling it.
    private fun TestScope.watch(vm: GameViewModel, onStatus: (EngineStatus) -> Unit): Job =
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.recognizer.status.collect(onStatus) }

    @Test
    fun immediateRetryRepairsTheGame() = runTest {
        withGame { vm ->
            runCurrent()
            isAnalysisBroken = true
            watch(vm) { if (it is EngineStatus.Failed) vm.requireEngine() }
            val paper = DrawingSession(vm.recognizer, vm.config)
            paper.document.begin(x = 1f, y = 1f, time = 0)
            paper.sample(GameState(phase = GamePhase.Drawing, isPaused = false), testScheduler.currentTime) { _, _ -> }
            runCurrent()
            assertTrue(vm.recognizer.status.value is EngineStatus.Ready)
            assertNull(vm.state.value.error)
            vm.assertEasyGameStarts()
        }
    }

    @Test
    fun immediateRequestReplacesAStart() = runTest {
        withGame { vm ->
            runCurrent()
            val watcher = watch(vm) { if (it == EngineStatus.Loading) vm.requireEngine() }
            vm.playAgain(mode = GameMode.DIFFICULT)
            runCurrent()
            assertEquals(AppRoute.Home, vm.state.value.route)
            assertEquals(DrawingDifficulty.EASY, vm.state.value.selectedModel)
            assertEquals("easy", vm.catalog?.run { ids.single() })
            // The superseded start never loads an engine.
            assertEquals(List(2) { DrawingDifficulty.EASY }, loads.map { it.second })
            watcher.cancel()
            vm.assertEasyGameStarts()
        }
    }

    @Test
    fun immediateRequestAfterHome() = runTest {
        isModelBroken = true
        withGame { vm ->
            runCurrent()
            assertNotNull(vm.state.value.error)
            isModelBroken = false
            watch(vm) { if (it == EngineStatus.Stopped) vm.requireEngine() }
            vm.home()
            assertTrue(vm.state.value.isLoading)
            // Play waits until there are prompts again.
            vm.playAgain(mode = GameMode.EASY)
            assertEquals(AppRoute.Home, vm.state.value.route)
            runCurrent()
            vm.assertEasyGameStarts()
        }
    }

    @Test
    fun clearedGameLoadsNothing() = runTest {
        withGame { vm ->
            runCurrent()
            watch(vm) { if (it == EngineStatus.Stopped) vm.requireEngine() }
            store.clear()
            runCurrent()
            assertEquals(EngineStatus.Stopped, vm.recognizer.status.value)
            assertEquals(1, loads.size)
        }
    }

    /** A page such as the profile never calls for the engine itself, so news about it arrive there as before. */
    @Test
    fun profilePageKeepsItsPlace() = gameTest { vm ->
        vm.openPage(AppRoute.Profile)
        vm.requireEngine()
        runCurrent()
        assertEquals(AppRoute.Profile, vm.state.value.route)
        assertFalse(vm.state.value.isLoading)
        vm.practice("rabbit")
        vm.begin(1f, 1f)
        vm.finish()
        val practice = vm.state.value
        vm.requireEngine()
        assertEquals(practice, vm.state.value)
        advanceTimeBy(1_000)
        assertEquals(GamePhase.Recognized, vm.state.value.phase)
        isAnalysisBroken = true
        vm.practice("castle")
        vm.begin(1f, 1f)
        vm.finish()
        advanceTimeBy(1_000)
        assertEquals("broken analysis", vm.state.value.error)
        assertFalse(vm.state.value.isDemoAllowed)
        assertEquals(AppRoute.Profile, vm.state.value.route)
        vm.home()
        assertNull(vm.state.value.error)
        assertEquals(AppRoute.Home, vm.state.value.route)
        assertEquals(EngineStatus.Stopped, vm.recognizer.status.value)
    }
}
