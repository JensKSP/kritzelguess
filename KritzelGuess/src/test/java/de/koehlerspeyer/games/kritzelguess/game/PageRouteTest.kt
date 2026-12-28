/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.game

import androidx.lifecycle.ViewModelStore
import de.koehlerspeyer.games.kritzelguess.data.LabelCatalog
import de.koehlerspeyer.games.kritzelguess.drawing.DrawingSnapshot
import de.koehlerspeyer.games.kritzelguess.ml.AnalysisEngine
import de.koehlerspeyer.games.kritzelguess.ml.AnalysisRequest
import de.koehlerspeyer.games.kritzelguess.ml.AnalysisResult
import de.koehlerspeyer.games.kritzelguess.ml.ClassifierInfo
import de.koehlerspeyer.games.kritzelguess.ml.DrawingDifficulty
import de.koehlerspeyer.games.kritzelguess.ml.ModelTiming
import de.koehlerspeyer.games.kritzelguess.ml.WritingDetection
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * Help, About, the profile page and the picture journey are pages of Home: leaving one ends no game and keeps the
 * loaded model.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class PageRouteTest {
    @Test
    fun pagesKeepTheModelLoaded() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        Dispatchers.setMain(dispatcher)
        val store = ViewModelStore()
        try {
            var closed = 0
            var cleared = 0
            // InferenceCoordinator owns this engine until the ViewModelStore is cleared.
            @Suppress("MissingUseCall")
            val engine =
                object : AnalysisEngine {
                    override val info = ClassifierInfo(LabelCatalog.parse("cat"), false)

                    override suspend fun analyze(request: AnalysisRequest) =
                        AnalysisResult(emptyList(), WritingDetection.Unavailable)

                    override fun close() {
                        closed++
                    }
                }
            val sessions =
                object : LocalGameSessionStore {
                    override fun load(): LocalGameCheckpoint? = null

                    override fun save(
                        state: GameState,
                        drawing: DrawingSnapshot,
                        models: List<DrawingDifficulty>,
                        timings: Map<DrawingDifficulty, ModelTiming>,
                    ) = Unit

                    override fun clear() {
                        cleared++
                    }
                }
            val vm =
                GameViewModel(
                    config = GameConfig(),
                    clock = MonotonicClock { testScheduler.currentTime },
                    createEngine = { _, _ -> engine },
                    workerDispatcherFactory = { dispatcher },
                    sessionStore = sessions,
                )
            store.put("game", vm)
            runCurrent()
            assertFalse(vm.state.value.isLoading)
            listOf(AppRoute.Help, AppRoute.About, AppRoute.Profile, AppRoute.Journey).forEach { page ->
                vm.openPage(page)
                assertEquals(page, vm.state.value.route)
                vm.home()
                assertEquals(AppRoute.Home, vm.state.value.route)
            }
            runCurrent()
            assertEquals(0, closed)
            assertEquals(0, cleared)
            assertFalse(vm.state.value.isLoading)
            // Only Home opens pages, and a game is no page.
            vm.openPage(AppRoute.Game)
            assertEquals(AppRoute.Home, vm.state.value.route)
        } finally {
            store.clear()
            runCurrent()
            Dispatchers.resetMain()
        }
    }

    @Test
    fun homeDismissesPageModelError() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        Dispatchers.setMain(dispatcher)
        val store = ViewModelStore()
        try {
            val vm =
                GameViewModel(
                    config = GameConfig(),
                    clock = MonotonicClock { testScheduler.currentTime },
                    createEngine = { _, _ -> error("broken model") },
                    workerDispatcherFactory = { dispatcher },
                )
            store.put("game", vm)
            // The model fails to load while Help is open.
            vm.openPage(AppRoute.Help)
            runCurrent()
            assertNotNull(vm.state.value.error)
            vm.home()
            assertEquals(AppRoute.Home, vm.state.value.route)
            assertNull(vm.state.value.error)
        } finally {
            store.clear()
            runCurrent()
            Dispatchers.resetMain()
        }
    }
}
