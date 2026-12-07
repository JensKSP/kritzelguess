/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.game

import androidx.lifecycle.ViewModelStore
import de.koehlerspeyer.games.kritzelguess.data.LabelCatalog
import de.koehlerspeyer.games.kritzelguess.data.labelKey
import de.koehlerspeyer.games.kritzelguess.ml.AnalysisEngine
import de.koehlerspeyer.games.kritzelguess.ml.AnalysisRequest
import de.koehlerspeyer.games.kritzelguess.ml.AnalysisResult
import de.koehlerspeyer.games.kritzelguess.ml.ClassifierInfo
import de.koehlerspeyer.games.kritzelguess.ml.DrawingDifficulty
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
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class MultiplayerViewModelTest {
    @Test
    fun difficultyProgression() = runTest {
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
                        @Suppress("MissingUseCall") EmptyEngine()
                    },
                    workerDispatcherFactory = { dispatcher },
                )
            store.put("game", vm)
            runCurrent()
            vm.setResumed(true)
            vm.playAgain(listOf("Ada"))
            val models = listOf(DrawingDifficulty.EASY, DrawingDifficulty.MEDIUM, DrawingDifficulty.HARD)
            val durations = listOf(60_000L, 45_000L, 30_000L)
            models.forEachIndexed { index, model ->
                runCurrent()
                assertEquals(GameMode.INCREASING, vm.state.value.gameMode)
                assertEquals(model, vm.state.value.selectedModel)
                assertEquals(durations[index], vm.state.value.roundDurationMs)
                assertEquals(model.maximumScore, vm.state.value.remainingScore)
                vm.startRound()
                vm.skip()
                vm.nextRound()
            }
            assertEquals(GamePhase.GameComplete, vm.state.value.phase)
            assertEquals(models, vm.state.value.roundResults.map { it.model })
        } finally {
            store.clear()
            runCurrent()
            Dispatchers.resetMain()
        }
    }

    @Test
    fun modelChangesAfterAllPlayers() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        Dispatchers.setMain(dispatcher)
        try {
            GameMode.entries.forEach { mode ->
                val store = ViewModelStore()
                try {
                    val vm =
                        GameViewModel(
                            config = GameConfig(),
                            clock = MonotonicClock { testScheduler.currentTime },
                            createEngine = { _, model ->
                                // The coordinator owns this factory result.
                                @Suppress("MissingUseCall") EmptyEngine(model)
                            },
                            workerDispatcherFactory = { dispatcher },
                        )
                    store.put("game", vm)
                    runCurrent()
                    vm.setResumed(true)
                    vm.setGameMode(mode)
                    runCurrent()
                    vm.playAgain(listOf("Ada", "Ben", "Cleo", "Dan"))
                    runCurrent()
                    val prompts = mutableSetOf<String>()
                    val models = mutableListOf<DrawingDifficulty>()
                    repeat(12) { turn ->
                        playMultiplayerTurn(vm = vm, turn = turn, prompts = prompts, models = models)
                    }
                    assertEquals(GamePhase.GameComplete, vm.state.value.phase)
                    assertEquals(12, vm.state.value.roundResults.size)
                    assertEquals(4, vm.state.value.players.size)
                    if (mode == GameMode.INCREASING) {
                        assertEquals(
                            listOf(DrawingDifficulty.EASY, DrawingDifficulty.MEDIUM, DrawingDifficulty.HARD),
                            models,
                        )
                    }
                    if (mode == GameMode.RANDOM) assertEquals(3, models.distinct().size)
                    vm.playAgain(listOf("Solo"))
                    runCurrent()
                    assertEquals(listOf("Solo"), vm.state.value.players)
                    assertEquals(0, vm.state.value.currentPlayerIndex)
                    assertTrue(vm.state.value.roundResults.isEmpty())
                } finally {
                    store.clear()
                    runCurrent()
                }
            }
        } finally {
            Dispatchers.resetMain()
        }
    }

    private fun TestScope.playMultiplayerTurn(
        vm: GameViewModel,
        turn: Int,
        prompts: MutableSet<String>,
        models: MutableList<DrawingDifficulty>,
    ) {
        val waiting = vm.state.value
        assertEquals(GamePhase.WaitingToDraw, waiting.phase)
        assertEquals(turn % 4, waiting.currentPlayerIndex)
        assertEquals(turn / 4 + 1, waiting.currentRound)
        assertTrue("Repeated object: ${waiting.target}", prompts.add(labelKey(waiting.target)))
        if (turn % 4 == 0) models += waiting.selectedModel
        assertEquals(models.last(), waiting.selectedModel)
        assertTrue(vm.document.isEmpty)
        assertTrue(waiting.guessHistory.isEmpty())
        advanceTimeBy(2000)
        runCurrent()
        assertEquals(0L, vm.state.value.elapsedMilliseconds)
        assertEquals(waiting.roundDurationMs, vm.state.value.roundTimeLeftMs)
        vm.startRound()
        vm.begin(1f, 1f)
        vm.finish()
        if (turn == 0) {
            advanceTimeBy(waiting.roundDurationMs)
            runCurrent()
        } else {
            vm.skip()
        }
        vm.nextRound()
        runCurrent()
    }

    @Test
    fun aliasesUniqueAcrossGames() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        Dispatchers.setMain(dispatcher)
        val store = ViewModelStore()
        try {
            val vm =
                GameViewModel(
                    config = GameConfig(),
                    clock = MonotonicClock { testScheduler.currentTime },
                    createEngine = { _, model ->
                        val labels =
                            when (model) {
                                DrawingDifficulty.EASY -> "power_outlet"
                                DrawingDifficulty.MEDIUM -> "power outlet\ncoffee cup"
                                DrawingDifficulty.HARD -> "power outlet\ncoffee cup\nalarm clock"
                            }
                        // The coordinator owns this factory result.
                        @Suppress("MissingUseCall") EmptyEngine(labels = labels)
                    },
                    workerDispatcherFactory = { dispatcher },
                )
            store.put("game", vm)
            runCurrent()
            vm.setResumed(true)
            repeat(20) {
                vm.playAgain()
                listOf("power_outlet", "coffee cup", "alarm clock").forEach { expected ->
                    runCurrent()
                    assertEquals(expected, vm.state.value.target)
                    vm.startRound()
                    vm.skip()
                    vm.nextRound()
                }
                assertEquals(GamePhase.GameComplete, vm.state.value.phase)
            }
        } finally {
            store.clear()
            runCurrent()
            Dispatchers.resetMain()
        }
    }

    private class EmptyEngine(
        model: DrawingDifficulty = DrawingDifficulty.EASY,
        labels: String =
            (1..20).joinToString("\n") {
                if (model == DrawingDifficulty.EASY) "label_$it" else "label $it"
            },
    ) : AnalysisEngine {
        override val info = ClassifierInfo(LabelCatalog.parse(labels), false)

        override suspend fun analyze(request: AnalysisRequest) =
            AnalysisResult(emptyList(), WritingDetection.Unavailable)

        override fun close() = Unit
    }
}
