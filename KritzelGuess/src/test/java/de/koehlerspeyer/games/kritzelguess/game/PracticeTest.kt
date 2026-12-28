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
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class PracticeTest {
    private val reducer = GameReducer()
    private val profile = GameState(route = AppRoute.Profile, isPaused = false, isDemo = false)

    @Test
    fun noDeadlineOrScore() {
        val active = reducer.practice(profile, "cat", 0)
        val later = MAX_ROUND_DURATION_MS * 10
        val paused = reducer.pause(reducer.tick(active, later), later)
        val resumed = reducer.resume(paused, later + 1)
        assertTrue(resumed.isDrawingEnabled)
        assertFalse(resumed.isTimedOut)
        val drawn = reducer.drawingChanged(resumed, later + 2)
        val guessed = analyze(drawn, "dog", later + 3)
        assertEquals("dog", guessed.guessHistory.single().label)
        val moreInk = reducer.drawingChanged(guessed, later + 4)
        val recognized = analyze(moreInk, "cat", later + 4 + guessed.guessIntervalMs)
        assertEquals(GamePhase.Recognized, recognized.phase)
        assertTrue(recognized.roundResults.isEmpty())
        assertFalse(recognized.isLocalCollectionWin)
        assertFalse(recognized.areAllTurnsFinished)
        assertEquals(0, recognized.totalScore)
    }

    // The bar over the robot shows how long its next guess still takes, also while the pen rests.
    @Test
    fun waitRunsWithoutNewInk() {
        val drawing = reducer.drawingChanged(reducer.practice(profile, "cat", 0), 100)
        val guessed = analyze(drawing, "dog", 200)
        val waiting = reducer.tick(guessed, 1_000)
        assertEquals(1_000L, waiting.elapsedMilliseconds)
        val due = reducer.tick(waiting, guessed.nextGuessAtMs + 5_000)
        assertEquals(guessed.nextGuessAtMs, due.elapsedMilliseconds)
        assertEquals("nothing moves until there is new ink", due, reducer.tick(due, guessed.nextGuessAtMs + 9_000))
    }

    private fun analyze(state: GameState, label: String, now: Long) =
        reducer.analysis(
            state = state,
            token = state.token,
            predictions = listOf(Prediction(label, .9f)),
            writingDetected = false,
            now = now,
        )

    @Test
    fun unchangedScribbleNeverWins() {
        val scribble = reducer.drawingChanged(reducer.practice(profile, "cat", 0), 100)
        val ranking = List(949) { Prediction("other $it", if (it < 3) .1f else .0005f) } + Prediction("cat", .0004f)
        var state =
            reducer.analysis(
                state = scribble,
                token = scribble.token,
                predictions = ranking,
                writingDetected = false,
                now = 200,
            )
        // Practice has no deadline. An hour used to be enough to reach every answer in the catalog.
        for (now in 1_000L..3_600_000L step 1_000) state = reducer.tick(state, now)
        assertTrue(state.isDrawingEnabled)
        assertEquals(listOf("other 0", "other 1", "other 2"), state.guessHistory.map { it.label })
    }

    @Test
    fun repeatRejectsOldGuesses() {
        val active = reducer.practice(profile, "cat", 0)
        val drawing = reducer.drawingChanged(active, 100)
        val repeat = reducer.drawingChanged(reducer.practice(drawing, "cat", 200), 300)
        val late =
            reducer.analysis(
                state = repeat,
                token = drawing.token,
                predictions = listOf(Prediction("cat", .9f)),
                writingDetected = false,
                now = 400,
            )
        assertEquals(repeat, late)
        assertTrue(late.guessHistory.isEmpty())
        assertTrue(late.isDrawingEnabled)
    }

    @Test
    fun practiceAfterMatch() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        Dispatchers.setMain(dispatcher)
        val store = ViewModelStore()
        try {
            val wins = mutableListOf<String>()
            // The inference worker closes each engine after a match or when the store is cleared.
            @Suppress("MissingUseCall")
            val game =
                GameViewModel(
                    config = GameConfig(),
                    clock = MonotonicClock { testScheduler.currentTime },
                    createEngine = { _, _ -> PracticeEngine() },
                    workerDispatcherFactory = { dispatcher },
                    collectDrawing = { target, _ -> wins.add(target) },
                )
            store.put("game", game)
            runCurrent()
            game.setResumed(true)
            game.setGameMode(GameMode.EASY)
            game.playAgain()
            game.home()
            game.openPage(AppRoute.Profile)
            // The chosen prompt can be outside the active game's Easy catalog.
            game.practice("castle")
            runCurrent()
            assertTrue(game.state.value.isDrawingEnabled)
            game.begin(100f, 100f)
            game.finish()
            game.clear()
            assertTrue(game.document.isEmpty)
            game.begin(200f, 200f)
            game.finish()
            advanceTimeBy(1_000)
            assertEquals(GamePhase.Recognized, game.state.value.phase)
            assertTrue(wins.isEmpty())
            game.practice(null)
            assertEquals(AppRoute.Profile, game.state.value.route)
            assertTrue(game.document.isEmpty)
            game.home()
            game.playAgain()
            assertFalse(game.state.value.isPractice)
            assertEquals("cat", game.state.value.target)
            assertTrue(game.state.value.remainingScore > 0)
        } finally {
            store.clear()
            runCurrent()
            Dispatchers.resetMain()
        }
    }

    private class PracticeEngine : AnalysisEngine {
        override val info = ClassifierInfo(LabelCatalog.parse("cat"), false)

        override suspend fun analyze(request: AnalysisRequest) =
            AnalysisResult(listOf(Prediction("castle", .9f)), WritingDetection.Unavailable)

        override fun close() = Unit
    }
}
