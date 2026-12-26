/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.game

import de.koehlerspeyer.games.kritzelguess.data.LabelCatalog
import de.koehlerspeyer.games.kritzelguess.ml.AnalysisEngine
import de.koehlerspeyer.games.kritzelguess.ml.AnalysisRequest
import de.koehlerspeyer.games.kritzelguess.ml.AnalysisResult
import de.koehlerspeyer.games.kritzelguess.ml.ClassifierInfo
import de.koehlerspeyer.games.kritzelguess.ml.DrawingDifficulty
import de.koehlerspeyer.games.kritzelguess.ml.InferenceCallbacks
import de.koehlerspeyer.games.kritzelguess.ml.Prediction
import de.koehlerspeyer.games.kritzelguess.ml.RecognitionEngine
import de.koehlerspeyer.games.kritzelguess.ml.WritingDetection
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class DrawingSessionTest {
    private val dispatcher: TestDispatcher = StandardTestDispatcher()
    private val requests = mutableListOf<AnalysisRequest>()
    private var analysisMs = 0L

    // RecognitionEngine owns the fake engine and closes it after stop.
    @Suppress("MissingUseCall")
    private val engine =
        RecognitionEngine(
            createEngine = { _, _ -> InkCounter() },
            workerDispatcherFactory = { dispatcher },
            callbacks = InferenceCallbacks(onReady = {}, onError = { throw it }),
        )

    /** Names the number of strokes it saw, so every answer tells which paper it is about. */
    private inner class InkCounter : AnalysisEngine {
        override val info = ClassifierInfo(LabelCatalog.parse("cat"), false)

        override suspend fun analyze(request: AnalysisRequest): AnalysisResult {
            requests += request
            delay(analysisMs)
            val label = "strokes ${request.drawing.strokes.size}"
            return AnalysisResult(listOf(Prediction(label, 1f)), WritingDetection.Unavailable)
        }

        override fun close() = Unit
    }

    /** A view model in miniature: one paper, its round and the answers it accepted. */
    private inner class Artist {
        val paper = DrawingSession(engine, GameConfig(sampleIntervalMs = SAMPLE_INTERVAL_MS))
        private val reducer = GameReducer()
        var round =
            GameState(
                route = AppRoute.Game,
                phase = GamePhase.Drawing,
                target = "cat",
                isPaused = false,
                startedAtMillis = 0,
                nextGuessAtMs = Long.MAX_VALUE,
            )
        val answers = mutableListOf<String>()

        fun stroke(now: Long = 0) {
            paper.document.begin(x = 1f, y = 1f, time = now)
            paper.document.finish()
            sync()
        }

        fun reset() {
            paper.reset()
            sync()
        }

        private fun sync() {
            round = round.copy(drawingRevision = paper.document.revision, editEpoch = paper.document.editEpoch)
        }

        fun sample(now: Long) =
            paper.sample(state = round, now = now) { request, result ->
                answers += result.predictions.single().label
                round = reducer.applyAnalysis(state = round, request = request, result = result, now = now)
            }
    }

    @Before
    fun setMain() {
        Dispatchers.setMain(dispatcher)
        engine.start(InferenceMode.REAL, DrawingDifficulty.EASY)
        dispatcher.scheduler.runCurrent()
    }

    @After
    fun resetMain() {
        engine.stop()
        dispatcher.scheduler.advanceUntilIdle()
        Dispatchers.resetMain()
    }

    /** A drawing without any match leaves its guess due, which must not remove the limit on model runs. */
    @Test
    fun overdueGuessKeepsSampleRate() = runTest {
        val paper = DrawingSession(engine, GameConfig(sampleIntervalMs = SAMPLE_INTERVAL_MS))
        paper.document.begin(x = 0f, y = 0f, time = 0)
        for (now in 0L..7000L step 50) {
            paper.document.append(x = now.toFloat(), y = 0f, time = now)
            val state =
                GameState(
                    phase = GamePhase.Drawing,
                    isPaused = false,
                    startedAtMillis = 0,
                    nextGuessAtMs = 5200,
                    drawingRevision = paper.document.revision,
                )
            paper.sample(state = state, now = now) { _, _ -> }
            runCurrent()
        }
        advanceUntilIdle()
        assertEquals(
            (0L..5000L step 500) + (5200L..6700L step 500),
            requests.map { it.token.sampledAtElapsedMs },
        )
    }

    @Test
    fun twoPapersShareTheEngine() = runTest {
        analysisMs = 300
        val game = Artist().apply { stroke() }
        val journey =
            Artist().apply {
                stroke()
                stroke()
            }
        game.sample(0)
        // The engine is busy with the other paper. Nothing is lost: this one stays due and is shown later.
        journey.sample(0)
        runCurrent()
        assertEquals(1, requests.size)
        advanceTimeBy(350)
        journey.sample(350)
        advanceTimeBy(350)
        assertEquals(listOf("strokes 1"), game.answers)
        assertEquals(listOf("strokes 2"), journey.answers)
        assertEquals(game.round.drawingRevision, game.round.lastAcceptedRevision)
        assertEquals(journey.round.drawingRevision, journey.round.lastAcceptedRevision)
        // The other paper's sample changed nothing about this one's own rhythm.
        game.stroke(700)
        game.sample(700)
        advanceTimeBy(350)
        assertEquals(listOf("strokes 1", "strokes 2"), game.answers)
        assertEquals(listOf("strokes 2"), journey.answers)
    }

    @Test
    fun resetRejectsALateAnswer() = runTest {
        analysisMs = 300
        val artist = Artist().apply { stroke() }
        artist.sample(0)
        runCurrent()
        artist.reset()
        artist.stroke(100)
        val fresh = artist.round
        advanceTimeBy(350)
        // The answer still arrives, but it is about the drawing that was put away.
        assertEquals(listOf("strokes 1"), artist.answers)
        assertEquals(fresh, artist.round)
        // The new drawing need not wait for the interval that began with the old one.
        artist.sample(350)
        advanceTimeBy(350)
        assertEquals(2, requests.size)
        assertEquals(artist.round.drawingRevision, artist.round.lastAcceptedRevision)
    }

    @Test
    fun replacedEngineSeesInkAgain() = runTest {
        analysisMs = 300
        val artist = Artist().apply { stroke() }
        artist.sample(0)
        runCurrent()
        engine.start(InferenceMode.REAL, DrawingDifficulty.EASY)
        advanceTimeBy(1000)
        assertTrue(artist.answers.isEmpty())
        assertFalse(engine.isBusy)
        // Unchanged ink counts as shown, although its answer was lost with the old engine.
        artist.sample(1000)
        runCurrent()
        assertEquals(1, requests.size)
        artist.paper.forgetSamples()
        artist.sample(1000)
        advanceTimeBy(350)
        assertEquals(2, requests.size)
        assertEquals(listOf("strokes 1"), artist.answers)
    }

    private companion object {
        const val SAMPLE_INTERVAL_MS = 500L
    }
}
