/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.game

import androidx.lifecycle.ViewModelStore
import de.koehlerspeyer.games.kritzelguess.data.LabelCatalog
import de.koehlerspeyer.games.kritzelguess.drawing.DrawingSnapshot
import de.koehlerspeyer.games.kritzelguess.drawing.Stroke
import de.koehlerspeyer.games.kritzelguess.drawing.StrokePoint
import de.koehlerspeyer.games.kritzelguess.ml.AnalysisEngine
import de.koehlerspeyer.games.kritzelguess.ml.AnalysisRequest
import de.koehlerspeyer.games.kritzelguess.ml.AnalysisResult
import de.koehlerspeyer.games.kritzelguess.ml.ClassifierInfo
import de.koehlerspeyer.games.kritzelguess.ml.DrawingDifficulty
import de.koehlerspeyer.games.kritzelguess.ml.ModelTiming
import de.koehlerspeyer.games.kritzelguess.ml.Prediction
import de.koehlerspeyer.games.kritzelguess.ml.WritingDetection
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.EOFException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class LocalGameRecoveryTest {
    @Test
    fun restoresSuspendedGame() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        Dispatchers.setMain(dispatcher)
        val owner = ViewModelStore()
        val disk = MemoryCheckpoint()
        // The inference coordinator closes each engine when its ViewModelStore is cleared.
        @Suppress("MissingUseCall")
        fun game() =
            GameViewModel(
                    config = GameConfig(targetAllowlist = setOf("cat")),
                    clock = MonotonicClock { testScheduler.currentTime },
                    createEngine = { _, _ -> RecoveryEngine() },
                    workerDispatcherFactory = { dispatcher },
                    sessionStore = disk,
                )
                .also { owner.put("game", it) }
        try {
            val first = game()
            runCurrent()
            first.setGameMode(GameMode.EASY)
            first.setRoundDuration(90_000)
            first.setResumed(true)
            first.playAgain(listOf("Ada", "Lin"))
            first.startRound()
            first.begin(300f, 300f)
            first.point(600f, 600f)
            first.finish()
            advanceTimeBy(6_000)
            runCurrent()
            first.setResumed(false)
            val suspended = first.state.value
            val ink = first.document.snapshot().strokes
            first.leaveNetworkRound()
            assertEquals(suspended.target, first.state.value.target)
            assertEquals(1, suspended.guessHistory.size)
            owner.clear()
            advanceTimeBy(60_000)
            val restored = game()
            assertTrue(restored.state.value.isPaused)
            runCurrent()
            assertEquals(suspended.target, restored.state.value.target)
            assertEquals(suspended.localSessionId, restored.state.value.localSessionId)
            assertEquals(suspended.guessHistory, restored.state.value.guessHistory)
            assertEquals(suspended.roundTimeLeftMs, restored.state.value.roundTimeLeftMs)
            assertEquals(ink, restored.document.snapshot().strokes)
            assertNull(restored.state.value.pendingToken)
            restored.setResumed(true)
            advanceTimeBy(1_000)
            runCurrent()
            assertEquals(suspended.roundTimeLeftMs, restored.state.value.roundTimeLeftMs)
            assertTrue(restored.state.value.isResumeHeld)
            restored.continueRound()
            advanceTimeBy(1_000)
            runCurrent()
            assertEquals(suspended.roundTimeLeftMs - 1_000, restored.state.value.roundTimeLeftMs)
            restored.skip()
            restored.nextRound()
            assertEquals(1, restored.state.value.currentPlayerIndex)
            assertEquals(90_000L, restored.state.value.roundDurationMs)
            restored.home()
            assertNull(disk.load())
            restored.playAgain()
            assertNotEquals(suspended.localSessionId, restored.state.value.localSessionId)
        } finally {
            owner.clear()
            runCurrent()
            Dispatchers.resetMain()
        }
    }

    @Test
    fun replayPreservesSavedStreak() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        Dispatchers.setMain(dispatcher)
        val owner = ViewModelStore()
        val disk = MemoryCheckpoint()
        val streak = GameFormat.ALL_YOU_CAN_DRAW
        val defaults = PlayDefaults(streak, mapOf(streak to GameMode.DIFFICULT), 25)
        val workers = mutableListOf<DrawingDifficulty>()
        var starts = 0
        @Suppress("MissingUseCall")
        fun game() =
            GameViewModel(
                    config = GameConfig(initialDefaults = defaults),
                    clock = MonotonicClock { testScheduler.currentTime },
                    createEngine = { _, model ->
                        workers += model
                        RecoveryEngine(if (model == DrawingDifficulty.EASY) "cat" else "dog")
                    },
                    workerDispatcherFactory = {
                        starts++
                        dispatcher
                    },
                    sessionStore = disk,
                )
                .also { owner.put("game", it) }
        try {
            saveCompletedStreak(disk)
            val previous = game()
            runCurrent()
            assertEquals(listOf(DrawingDifficulty.EASY), workers)
            previous.setResumed(true)
            previous.playAgain(listOf("New player"), GameMode.DIFFICULT)
            assertTrue(previous.state.value.isLoading)
            previous.setResumed(false)
            val saved = requireNotNull(disk.load())
            assertEquals(GameMode.EASY, saved.state.gameMode)
            assertEquals(DrawingDifficulty.EASY, saved.state.selectedModel)
            assertEquals(listOf("Ada"), saved.state.players)
            assertEquals(GameMode.EASY.roundModels(), saved.roundModels)
            assertEquals(60_000L, saved.timings.getValue(DrawingDifficulty.EASY).durationMs)
            owner.clear()
            runCurrent()
            val recovered = game()
            runCurrent()
            assertNull(recovered.state.value.error)
            assertEquals("cat", recovered.state.value.target)
            recovered.playAgain(listOf("Lin"), GameMode.DIFFICULT)
            runCurrent()
            assertEquals(DrawingDifficulty.HARD, recovered.state.value.selectedModel)
            assertEquals("dog", recovered.state.value.target)
            assertEquals(7_500L, recovered.state.value.roundDurationMs)
            assertEquals(listOf("Lin"), recovered.state.value.players)
            assertTrue(recovered.state.value.roundResults.isEmpty())
            owner.clear()
            disk.clear()
            starts = 0
            val fresh = game()
            runCurrent()
            assertEquals(1, starts)
            assertEquals(DrawingDifficulty.HARD, fresh.state.value.selectedModel)
        } finally {
            owner.clear()
            runCurrent()
            Dispatchers.resetMain()
        }
    }

    private fun saveCompletedStreak(disk: MemoryCheckpoint) {
        disk.save(
            state =
                GameState(
                    route = AppRoute.Game,
                    phase = GamePhase.GameComplete,
                    format = GameFormat.ALL_YOU_CAN_DRAW,
                    gameMode = GameMode.EASY,
                    players = listOf("Ada"),
                    target = "cat",
                    roundResults =
                        listOf(
                            RoundResult(
                                target = "bird",
                                elapsedMilliseconds = 4_000,
                                points = 1,
                                outcome = RoundOutcome.RECOGNIZED,
                            ),
                            RoundResult(
                                target = "cat",
                                elapsedMilliseconds = 0,
                                points = 0,
                                outcome = RoundOutcome.SKIPPED,
                            ),
                        ),
                ),
            drawing = DrawingSnapshot(strokes = emptyList(), revision = 0, editEpoch = 0),
            models = GameMode.EASY.roundModels(),
            timings = gameTimingProfiles(GameConfig()),
        )
    }

    @Test
    fun nearbyReplacesPendingWorker() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        Dispatchers.setMain(dispatcher)
        val owner = ViewModelStore()
        try {
            @Suppress("MissingUseCall")
            val game =
                GameViewModel(
                    config = GameConfig(),
                    clock = MonotonicClock { testScheduler.currentTime },
                    createEngine = { _, model ->
                        RecoveryEngine(if (model == DrawingDifficulty.EASY) "cat" else "dog")
                    },
                    workerDispatcherFactory = { dispatcher },
                )
            owner.put("game", game)
            runCurrent()
            game.setResumed(true)
            game.playAgain(listOf("Ada"), GameMode.DIFFICULT)
            assertTrue(game.state.value.isLoading)
            game.prepareNetworkRound(
                LocalMultiplayerRound(
                    targetId = "cat",
                    difficulty = DrawingDifficulty.EASY,
                    durationMs = 60_000,
                    number = 1,
                    totalRounds = 3,
                    format = GameFormat.POINTS_CHALLENGE,
                ),
            )
            advanceTimeBy(100)
            runCurrent()
            assertNull(game.state.value.error)
            assertTrue(game.state.value.isNetworkGame)
            assertEquals(listOf("cat"), game.catalog?.ids)
            assertTrue(game.startNetworkRound(1_000))
        } finally {
            owner.clear()
            runCurrent()
            Dispatchers.resetMain()
        }
    }

    @Test
    fun rejectsInvalidCheckpoints() {
        assertThrows(IllegalArgumentException::class.java) {
            DataInputStream(byteArrayOf(0, 0, 0, 99).inputStream()).use(LocalGameCheckpointCodec::read)
        }
        assertThrows(EOFException::class.java) {
            DataInputStream(byteArrayOf(0, 0, 0, 1).inputStream()).use(LocalGameCheckpointCodec::read)
        }
    }

    @Test
    fun restoresShortRounds() {
        val timings =
            gameTimingProfiles(GameConfig()).mapValues { (level, timing) ->
                timing.copy(durationMs = level.drawingTimeMs(25))
            }
        val model = DrawingDifficulty.HARD
        val current = GameState(route = AppRoute.Game, target = "cat").withDifficulty(model, timings.getValue(model))
        val disk = MemoryCheckpoint()
        disk.save(
            state = current,
            drawing = DrawingSnapshot(strokes = emptyList(), revision = 0, editEpoch = 0),
            models = GameMode.INCREASING.roundModels(),
            timings = timings,
        )
        val restored = requireNotNull(disk.load())
        assertEquals(7_500L, restored.state.roundDurationMs)
        assertEquals(timings, restored.timings)
    }

    @Test
    fun restoresHowFarUndoGoes() {
        val line = Stroke(points = listOf(StrokePoint(x = 1f, y = 2f, timestampMs = 3)), width = 24f)
        val erased = DrawingSnapshot(strokes = listOf(line, line), revision = 0, editEpoch = 0, penStrokes = 1)
        val disk = MemoryCheckpoint()
        disk.save(
            state = GameState(route = AppRoute.Game, target = "cat"),
            drawing = erased,
            models = listOf(DrawingDifficulty.EASY),
            timings = gameTimingProfiles(GameConfig()),
        )
        assertEquals(erased, disk.load()?.drawing)
        // A game that version 1.3 saved, before there was an eraser.
        disk.change { bytes -> bytes.copyOf(bytes.size - Int.SIZE_BYTES).also { it[Int.SIZE_BYTES - 1] = 1 } }
        assertEquals(erased.copy(penStrokes = 2), disk.load()?.drawing)
    }

    @Test
    fun restoresFinalPlayerAwards() {
        val result =
            RoundResult(
                target = "cat",
                elapsedMilliseconds = 4_000,
                points = 900,
                outcome = RoundOutcome.RECOGNIZED,
                playerIndex = 1,
            )
        val state =
            GameState(
                target = "cat",
                route = AppRoute.Game,
                phase = GamePhase.Recognized,
                players = listOf("Ada", "Lin"),
                roundResults = listOf(result),
                accumulatedMs = 4_000,
                currentPlayerIndex = 1,
            )
        val disk = MemoryCheckpoint()
        disk.save(
            state = state,
            drawing = DrawingSnapshot(strokes = emptyList(), revision = 10, editEpoch = 20),
            models = listOf(DrawingDifficulty.EASY),
            timings = gameTimingProfiles(GameConfig()),
        )
        val restored = requireNotNull(disk.load())
        assertEquals(listOf(result), restored.state.roundResults)
        assertEquals(900, restored.state.currentPlayerScore)
        assertFalse(restored.state.isDrawingEnabled)
        assertTrue(restored.state.guesses.isEmpty())
        assertEquals(4_000L, restored.state.elapsedMilliseconds)
    }
}

private class MemoryCheckpoint : LocalGameSessionStore {
    private var bytes: ByteArray? = null

    override fun load() = bytes?.let { DataInputStream(it.inputStream()).use(LocalGameCheckpointCodec::read) }

    override fun clear() {
        bytes = null
    }

    fun change(update: (ByteArray) -> ByteArray) {
        bytes = bytes?.let(update)
    }

    override fun save(
        state: GameState,
        drawing: DrawingSnapshot,
        models: List<DrawingDifficulty>,
        timings: Map<DrawingDifficulty, ModelTiming>,
    ) {
        bytes =
            ByteArrayOutputStream().use { output ->
                DataOutputStream(output).use { data ->
                    LocalGameCheckpointCodec.write(
                        LocalGameCheckpoint(state = state, drawing = drawing, roundModels = models, timings = timings),
                        data,
                    )
                }
                output.toByteArray()
            }
    }
}

private class RecoveryEngine(ids: String = "cat\ndog") : AnalysisEngine {
    override val info = ClassifierInfo(LabelCatalog.parse(ids), false)

    override suspend fun analyze(request: AnalysisRequest) =
        AnalysisResult(listOf(Prediction("dog", .9f)), WritingDetection.Unavailable)

    override fun close() = Unit
}
