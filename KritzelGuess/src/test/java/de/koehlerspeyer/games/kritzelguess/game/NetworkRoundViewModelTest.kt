/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.game

import androidx.lifecycle.ViewModelStore
import de.koehlerspeyer.games.kritzelguess.data.LabelCatalog
import de.koehlerspeyer.games.kritzelguess.drawing.DrawingReplayEventType
import de.koehlerspeyer.games.kritzelguess.drawing.recordedReplay
import de.koehlerspeyer.games.kritzelguess.game.multiplayer.MultiplayerRound
import de.koehlerspeyer.games.kritzelguess.game.multiplayer.localStartAtMs
import de.koehlerspeyer.games.kritzelguess.ml.AnalysisEngine
import de.koehlerspeyer.games.kritzelguess.ml.AnalysisRequest
import de.koehlerspeyer.games.kritzelguess.ml.AnalysisResult
import de.koehlerspeyer.games.kritzelguess.ml.ClassifierInfo
import de.koehlerspeyer.games.kritzelguess.ml.DrawingDifficulty
import de.koehlerspeyer.games.kritzelguess.ml.Prediction
import de.koehlerspeyer.games.kritzelguess.ml.WritingDetection
import kotlinx.coroutines.CoroutineDispatcher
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
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class NetworkRoundViewModelTest {
    @Test
    fun reconnectPausePreservesInk() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        Dispatchers.setMain(dispatcher)
        val store = ViewModelStore()
        try {
            var warmups = 0
            val vm = createNetworkGame(dispatcher) { warmups++ }
            store.put("game", vm)
            runCurrent()
            vm.setResumed(true)
            prepareSharedRound(vm)
            assertTrue(vm.state.value.isLoading)
            assertFalse(vm.startNetworkRound(3_000))
            runCurrent()
            assertEquals(1, warmups)
            assertFalse(vm.state.value.isLoading)
            assertTrue(vm.startNetworkRound(3_000))
            advanceTimeBy(2_900)
            runCurrent()
            assertEquals(GamePhase.WaitingToDraw, vm.state.value.phase)
            advanceTimeBy(200)
            runCurrent()
            assertEquals(GamePhase.Drawing, vm.state.value.phase)
            assertEquals(3_000L, vm.state.value.startedAtMillis)
            vm.begin(100f, 100f)
            vm.point(200f, 200f)
            vm.pauseNetworkRound()
            val ink = vm.document.snapshot().strokes
            val elapsed = vm.state.value.elapsedMilliseconds
            assertTrue(vm.state.value.isPaused)
            vm.setResumed(false)
            vm.setResumed(true)
            assertTrue(vm.state.value.isPaused)
            advanceTimeBy(20_000)
            runCurrent()
            assertEquals(elapsed, vm.state.value.elapsedMilliseconds)
            assertEquals(ink, vm.document.snapshot().strokes)
            vm.resumeNetworkRound()
            assertFalse(vm.state.value.isPaused)
            advanceTimeBy(29_900)
            runCurrent()
            assertEquals(GamePhase.TurnFailed, vm.state.value.phase)
            assertEquals(RoundOutcome.TIMED_OUT, vm.state.value.run { roundResults.single().outcome })
            assertNotNull(vm.document.recordedReplay())
            assertEquals(30_000L, vm.document.recordedReplay()?.durationMs)
            assertEquals(2, vm.state.value.currentRound)
            vm.nextRound()
            assertEquals(2, vm.state.value.currentRound)
            vm.leaveNetworkRound()
            assertFalse(vm.state.value.isNetworkGame)
        } finally {
            store.clear()
            runCurrent()
            Dispatchers.resetMain()
        }
    }

    @Test
    fun resumeFollowsSharedPause() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        Dispatchers.setMain(dispatcher)
        val store = ViewModelStore()
        try {
            val vm = createNetworkGame(dispatcher) {}
            store.put("game", vm)
            runCurrent()
            vm.setResumed(true)
            prepareSharedRound(vm)
            vm.startNetworkRound(3_000)
            runCurrent()
            assertTrue(vm.startNetworkRound(3_000))
            advanceTimeBy(3_100)
            runCurrent()
            assertEquals(GamePhase.Drawing, vm.state.value.phase)
            // The resume arrives a second late: the host paused for 3 s and this device for 4 s. The shared start moved
            // to 6 s, so the round resumes a second back and ends at 36 s on this device's clock, not a second later.
            vm.pauseNetworkRound()
            advanceTimeBy(4_000)
            vm.resumeNetworkRound(sharedStartMs = 6_000)
            assertFalse(vm.state.value.isPaused)
            assertEquals(6_100L, vm.state.value.startedAtMillis)
            advanceTimeBy(1_000)
            runCurrent()
            // Now the pause arrives a second late: the host paused for 3 s and this device for 2 s. The round stays
            // paused, and does not take ink, until the host's pause would have ended. It then ends at 39 s.
            vm.pauseNetworkRound()
            val elapsed = vm.state.value.elapsedMilliseconds
            advanceTimeBy(2_000)
            vm.resumeNetworkRound(sharedStartMs = 9_000)
            assertEquals(11_100L, vm.networkResumeAtMs.value)
            vm.begin(100f, 100f)
            advanceTimeBy(500)
            runCurrent()
            assertTrue(vm.state.value.isPaused)
            assertEquals(elapsed, vm.state.value.elapsedMilliseconds)
            advanceTimeBy(600)
            runCurrent()
            assertFalse(vm.state.value.isPaused)
            assertNull(vm.networkResumeAtMs.value)
            // A stroke with half a second left stays in the replay: its clock and the round's never part.
            advanceTimeBy(27_300)
            runCurrent()
            vm.begin(100f, 100f)
            vm.point(150f, 150f)
            vm.finish()
            advanceTimeBy(400)
            runCurrent()
            assertEquals(GamePhase.Drawing, vm.state.value.phase)
            advanceTimeBy(100)
            runCurrent()
            assertEquals(GamePhase.TurnFailed, vm.state.value.phase)
            val replay = checkNotNull(vm.document.recordedReplay())
            assertEquals(30_000L, replay.durationMs)
            assertEquals(1, replay.events.count { it.type == DrawingReplayEventType.BEGIN })
        } finally {
            store.clear()
            runCurrent()
            Dispatchers.resetMain()
        }
    }

    @Test
    fun lateResumeEndsExpiredRound() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        Dispatchers.setMain(dispatcher)
        val store = ViewModelStore()
        try {
            val vm = createNetworkGame(dispatcher) {}
            store.put("game", vm)
            runCurrent()
            vm.setResumed(true)
            prepareSharedRound(vm)
            vm.startNetworkRound(3_000)
            runCurrent()
            assertTrue(vm.startNetworkRound(3_000))
            advanceTimeBy(3_100)
            runCurrent()
            // The host's pause ended in time for a deadline at 36 s, but its resume reaches this device after it.
            vm.pauseNetworkRound()
            advanceTimeBy(33_210)
            vm.resumeNetworkRound(sharedStartMs = 6_000)
            assertEquals(GamePhase.TurnFailed, vm.state.value.phase)
            assertFalse(vm.state.value.isDrawingEnabled)
        } finally {
            store.clear()
            runCurrent()
            Dispatchers.resetMain()
        }
    }

    @Test
    fun pendingStartResumesAtOnce() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        Dispatchers.setMain(dispatcher)
        val store = ViewModelStore()
        try {
            val vm = createNetworkGame(dispatcher) {}
            store.put("game", vm)
            runCurrent()
            vm.setResumed(true)
            prepareSharedRound(vm)
            vm.startNetworkRound(3_500)
            runCurrent()
            assertTrue(vm.startNetworkRound(3_500))
            advanceTimeBy(3_400)
            runCurrent()
            // The host paused from 0.5 s to 4.5 s, but its pause reached this device only at 3.4 s. The start moves to
            // 7.5 s, and the round takes no ink before it, so the countdown to it shows at once.
            vm.pauseNetworkRound()
            advanceTimeBy(1_100)
            vm.resumeNetworkRound(sharedStartMs = 7_500)
            assertFalse(vm.state.value.isPaused)
            assertNull(vm.networkResumeAtMs.value)
            advanceTimeBy(2_950)
            runCurrent()
            assertEquals(GamePhase.WaitingToDraw, vm.state.value.phase)
            advanceTimeBy(50)
            runCurrent()
            assertEquals(GamePhase.Drawing, vm.state.value.phase)
            assertEquals(7_500L, vm.state.value.startedAtMillis)
        } finally {
            store.clear()
            runCurrent()
            Dispatchers.resetMain()
        }
    }

    @Test
    fun earlyStartWaitsForSharedStart() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        Dispatchers.setMain(dispatcher)
        val store = ViewModelStore()
        try {
            val vm = createNetworkGame(dispatcher) {}
            store.put("game", vm)
            runCurrent()
            vm.setResumed(true)
            prepareSharedRound(vm)
            vm.startNetworkRound(3_000)
            runCurrent()
            assertTrue(vm.startNetworkRound(3_000))
            advanceTimeBy(4_000)
            runCurrent()
            assertEquals(GamePhase.Drawing, vm.state.value.phase)
            // The host paused during the countdown and moved the start to 5 s, but the pause reached this device a
            // second after its own start, while the countdown still hid the canvas. That second does not count, even
            // though the resume reaches this device only after the shared start, when the match already draws.
            vm.pauseNetworkRound(isCountingDown = true)
            advanceTimeBy(1_100)
            vm.resumeNetworkRound(sharedStartMs = 5_000)
            assertEquals(GamePhase.WaitingToDraw, vm.state.value.phase)
            assertFalse(vm.state.value.isPaused)
            assertNull(vm.networkResumeAtMs.value)
            advanceTimeBy(50)
            runCurrent()
            assertEquals(GamePhase.Drawing, vm.state.value.phase)
            assertEquals(5_000L, vm.state.value.startedAtMillis)
            assertEquals(0L, vm.state.value.accumulatedMs)
            vm.begin(100f, 100f)
            vm.point(150f, 150f)
            vm.finish()
            advanceTimeBy(29_800)
            runCurrent()
            assertEquals(GamePhase.Drawing, vm.state.value.phase)
            advanceTimeBy(50)
            runCurrent()
            assertEquals(GamePhase.TurnFailed, vm.state.value.phase)
            val replay = checkNotNull(vm.document.recordedReplay())
            assertEquals(30_000L, replay.durationMs)
            assertEquals(1, replay.events.count { it.type == DrawingReplayEventType.BEGIN })
        } finally {
            store.clear()
            runCurrent()
            Dispatchers.resetMain()
        }
    }

    @Test
    fun correctionMovesStartEarlier() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        Dispatchers.setMain(dispatcher)
        val store = ViewModelStore()
        try {
            val vm = createNetworkGame(dispatcher) {}
            store.put("game", vm)
            runCurrent()
            vm.setResumed(true)
            prepareSharedRound(vm)
            vm.startNetworkRound(3_000)
            runCurrent()
            assertTrue(vm.startNetworkRound(3_000))
            advanceTimeBy(1_000)
            runCurrent()
            // The host paused for 0.1 s before the start, and a clock-offset correction of 0.2 s arrived since the
            // round was scheduled, so the shared start is now at 2.9 s on this device's clock: earlier than planned.
            vm.pauseNetworkRound()
            advanceTimeBy(100)
            vm.resumeNetworkRound(sharedStartMs = 2_900)
            assertNull(vm.networkResumeAtMs.value)
            advanceTimeBy(1_750)
            runCurrent()
            assertEquals(GamePhase.WaitingToDraw, vm.state.value.phase)
            advanceTimeBy(50)
            runCurrent()
            assertEquals(GamePhase.Drawing, vm.state.value.phase)
            assertEquals(2_900L, vm.state.value.startedAtMillis)
        } finally {
            store.clear()
            runCurrent()
            Dispatchers.resetMain()
        }
    }

    @Test
    fun resumeMovesPendingStart() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        Dispatchers.setMain(dispatcher)
        val store = ViewModelStore()
        try {
            val vm = createNetworkGame(dispatcher) {}
            store.put("game", vm)
            runCurrent()
            vm.setResumed(true)
            prepareSharedRound(vm)
            vm.startNetworkRound(3_000)
            runCurrent()
            assertTrue(vm.startNetworkRound(3_000))
            advanceTimeBy(1_000)
            runCurrent()
            // A connection pause before the start: the host paused for 3 s and this device for 4 s.
            vm.pauseNetworkRound()
            advanceTimeBy(4_000)
            vm.resumeNetworkRound(sharedStartMs = 6_000)
            advanceTimeBy(900)
            runCurrent()
            assertEquals(GamePhase.WaitingToDraw, vm.state.value.phase)
            advanceTimeBy(100)
            runCurrent()
            assertEquals(GamePhase.Drawing, vm.state.value.phase)
            assertEquals(6_000L, vm.state.value.startedAtMillis)
        } finally {
            store.clear()
            runCurrent()
            Dispatchers.resetMain()
        }
    }

    @Test
    fun lateScheduleIncludesPause() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        Dispatchers.setMain(dispatcher)
        val store = ViewModelStore()
        try {
            val vm = createNetworkGame(dispatcher) {}
            store.put("game", vm)
            runCurrent()
            vm.setResumed(true)
            prepareSharedRound(vm)
            runCurrent()
            val proposal =
                MultiplayerRound(
                    number = 2,
                    targetId = "cat",
                    difficulty = DrawingDifficulty.EASY,
                    durationMs = 30_000,
                    participantIds = listOf("self"),
                    startsAtMs = 3_000,
                )
            // No local schedule existed while the host paused for five seconds.
            advanceTimeBy(5_000)
            runCurrent()
            val localStart = proposal.localStartAtMs(accumulatedPauseMs = 5_000, clockOffsetMs = 200)
            assertEquals(3_000L, proposal.startsAtMs)
            assertEquals(7_800L, localStart)
            assertTrue(vm.startNetworkRound(localStart))
            assertEquals(GamePhase.WaitingToDraw, vm.state.value.phase)
            advanceTimeBy(2_700)
            runCurrent()
            assertEquals(GamePhase.WaitingToDraw, vm.state.value.phase)
            advanceTimeBy(100)
            runCurrent()
            assertEquals(GamePhase.Drawing, vm.state.value.phase)
            assertEquals(7_800L, vm.state.value.startedAtMillis)
            assertEquals(0L, vm.state.value.elapsedMilliseconds)
        } finally {
            store.clear()
            runCurrent()
            Dispatchers.resetMain()
        }
    }

    @Test
    fun resumeReanalyzesUnchangedInk() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        Dispatchers.setMain(dispatcher)
        val store = ViewModelStore()
        try {
            val vm = createNetworkGame(dispatcher, predictions = listOf(Prediction("cat", 1f))) {}
            store.put("game", vm)
            runCurrent()
            vm.setResumed(true)
            prepareSharedRound(vm)
            runCurrent()
            assertTrue(vm.startNetworkRound(0))
            vm.begin(100f, 100f)
            vm.point(200f, 200f)
            vm.finish()
            advanceTimeBy(100)
            runCurrent()
            assertEquals(0, vm.state.value.guessAttempts)
            assertTrue(vm.state.value.pendingGuesses.isNotEmpty())
            val ink = vm.document.snapshot().strokes
            vm.pauseNetworkRound()
            advanceTimeBy(5_000)
            runCurrent()
            vm.resumeNetworkRound()
            advanceTimeBy(vm.state.value.firstGuessDelayMs)
            runCurrent()
            assertEquals(ink, vm.document.snapshot().strokes)
            assertEquals(GamePhase.Recognized, vm.state.value.phase)
            assertEquals(1, vm.state.value.guessAttempts)
        } finally {
            store.clear()
            runCurrent()
            Dispatchers.resetMain()
        }
    }

    private fun prepareSharedRound(vm: GameViewModel) {
        vm.prepareNetworkRound(
            LocalMultiplayerRound(
                targetId = "cat",
                difficulty = DrawingDifficulty.EASY,
                durationMs = 30_000,
                number = 2,
                totalRounds = 3,
                format = GameFormat.POINTS_CHALLENGE,
            ),
        )
    }

    private fun TestScope.createNetworkGame(
        dispatcher: CoroutineDispatcher,
        predictions: List<Prediction> = emptyList(),
        warmed: () -> Unit,
    ): GameViewModel {
        // InferenceCoordinator owns the fake engine until the store is cleared.
        @Suppress("MissingUseCall")
        val engine =
            object : AnalysisEngine {
                override val info = ClassifierInfo(LabelCatalog.parse("cat"), false)

                override suspend fun analyze(request: AnalysisRequest) =
                    AnalysisResult(predictions, WritingDetection.Unavailable)

                override suspend fun warmUp() = warmed()

                override fun close() = Unit
            }
        return GameViewModel(
            config = GameConfig(),
            clock = MonotonicClock { testScheduler.currentTime },
            createEngine = { _, _ -> engine },
            workerDispatcherFactory = { dispatcher },
        )
    }
}
