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
import de.koehlerspeyer.games.kritzelguess.ml.Prediction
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
class DrawingCollectionTest {
    private val saved = mutableListOf<Pair<String, DrawingSnapshot>>()

    @Test
    fun onlyFirstPlayerKeepsInk() = withGame { game ->
        game.playAgain(listOf("First", "Guest"))
        game.startRound()
        game.begin(x = 300f, y = 400f)
        game.point(x = 500f, y = 600f)
        val ink = game.document.snapshot().strokes
        advanceTimeBy(4_000)
        assertEquals(GamePhase.Recognized, game.state.value.phase)
        game.nextRound()
        game.startRound()
        assertEquals(1, game.state.value.currentPlayerIndex)
        game.begin(x = 700f, y = 400f)
        advanceTimeBy(4_000)
        assertEquals(GamePhase.Recognized, game.state.value.phase)
        game.nextRound()
        game.startRound()
        assertEquals(0, game.state.value.currentPlayerIndex)
        game.begin(x = 900f, y = 200f)
        game.skip()
        game.home()
        runCurrent()
        assertEquals("cat", saved.single().first)
        assertEquals(ink, saved.single().second.strokes)
    }

    @Test
    fun demoAndAbandonedInkIgnored() {
        withGame(demo = true) { game ->
            game.playAgain()
            game.startRound()
            game.begin(x = 300f, y = 400f)
            advanceTimeBy(4_000)
            assertEquals(GamePhase.Recognized, game.state.value.phase)
        }
        withGame { game ->
            game.playAgain()
            game.startRound()
            game.begin(x = 300f, y = 400f)
            game.home()
            runCurrent()
        }
        assertTrue(saved.isEmpty())
    }

    @Test
    fun recognitionCollectsOnce() = withGame { game ->
        game.setFormat(GameFormat.ALL_YOU_CAN_DRAW)
        game.playAgain()
        game.startRound()
        game.begin(x = 300f, y = 400f)
        advanceTimeBy(4_000)
        assertEquals(GamePhase.Recognized, game.state.value.phase)
        game.setResumed(false)
        game.setResumed(true)
        game.nextRound()
        runCurrent()
        assertEquals("cat", saved.single().first)
    }

    @Test
    fun keepsLatestWinThroughMisses() = withGame { game ->
        game.playAgain()
        game.startRound()
        game.begin(x = 300f, y = 400f)
        advanceTimeBy(4_000)
        game.nextRound()
        game.begin(x = 600f, y = 500f)
        val latest = game.document.snapshot().strokes
        advanceTimeBy(4_000)
        game.nextRound()
        game.begin(x = 800f, y = 500f)
        game.skip()
        runCurrent()
        assertEquals(GamePhase.Skipped, game.state.value.phase)
        assertEquals(listOf("cat", "cat"), saved.map { it.first })
        assertEquals(latest, saved.last().second.strokes)
    }

    @Test
    fun nearbyTimeoutDoesNotSave() = withGame { game ->
        startNearby(game)
        advanceTimeBy(29_990)
        game.begin(x = 300f, y = 400f)
        advanceTimeBy(100)
        assertEquals(GamePhase.TurnFailed, game.state.value.phase)
        game.leaveNetworkRound()
        runCurrent()
        assertTrue(saved.isEmpty())
    }

    @Test
    fun nearbyWinKeepsLocalDrawing() = withGame { game ->
        startNearby(game)
        advanceTimeBy(100)
        game.begin(x = 300f, y = 400f)
        val ink = game.document.snapshot().strokes
        advanceTimeBy(4_000)
        assertEquals(GamePhase.Recognized, game.state.value.phase)
        game.leaveNetworkRound()
        runCurrent()
        assertEquals(ink, saved.single().second.strokes)
    }

    private fun TestScope.startNearby(game: GameViewModel) {
        game.prepareNetworkRound(
            LocalMultiplayerRound(
                targetId = "cat",
                difficulty = DrawingDifficulty.EASY,
                durationMs = 30_000,
                number = 1,
                totalRounds = 1,
                format = GameFormat.POINTS_CHALLENGE,
            ),
        )
        runCurrent()
        assertTrue(game.startNetworkRound(0))
    }

    private fun withGame(demo: Boolean = false, test: TestScope.(GameViewModel) -> Unit) = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        Dispatchers.setMain(dispatcher)
        val store = ViewModelStore()
        try {
            // The coordinator owns this engine until the store is cleared.
            @Suppress("MissingUseCall")
            val engine =
                object : AnalysisEngine {
                    override val info = ClassifierInfo(LabelCatalog.parse("cat"), demo)

                    override suspend fun analyze(request: AnalysisRequest) =
                        AnalysisResult(listOf(Prediction("cat", 1f)), WritingDetection.Unavailable)

                    override fun close() = Unit
                }
            val game =
                GameViewModel(
                    config = GameConfig(),
                    clock = MonotonicClock { testScheduler.currentTime },
                    createEngine = { _, _ -> engine },
                    workerDispatcherFactory = { dispatcher },
                    collectDrawing = { target, snapshot -> saved += target to snapshot },
                )
            store.put("game", game)
            runCurrent()
            game.setResumed(true)
            game.setGameMode(GameMode.EASY)
            test(game)
        } finally {
            store.clear()
            runCurrent()
            Dispatchers.resetMain()
        }
    }
}
