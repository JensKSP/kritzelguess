/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess

import android.os.Looper
import android.os.SystemClock
import android.util.Log
import androidx.lifecycle.ViewModelStore
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import de.koehlerspeyer.games.kritzelguess.game.GameConfig
import de.koehlerspeyer.games.kritzelguess.game.GameMode
import de.koehlerspeyer.games.kritzelguess.game.GamePhase
import de.koehlerspeyer.games.kritzelguess.game.GameState
import de.koehlerspeyer.games.kritzelguess.game.GameViewModel
import de.koehlerspeyer.games.kritzelguess.game.MonotonicClock
import de.koehlerspeyer.games.kritzelguess.ml.AnalysisEngine
import de.koehlerspeyer.games.kritzelguess.ml.AnalysisRequest
import de.koehlerspeyer.games.kritzelguess.ml.AnalysisResult
import de.koehlerspeyer.games.kritzelguess.ml.ClassifierFactory
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SamplingDiagnosticTest {
    @Test
    fun sampledBitmapInference() = runBlocking {
        val assets = InstrumentationRegistry.getInstrumentation().targetContext.assets
        val probe = RealSamplingProbe()
        val store = ViewModelStore()
        val vm =
            withContext(Dispatchers.Main) {
                GameViewModel(
                        config = GameConfig(minimumGuessConfidence = .99f),
                        clock = MonotonicClock { SystemClock.elapsedRealtime() },
                        createEngine = { mode, model ->
                            assertNotEquals(Looper.getMainLooper(), Looper.myLooper())
                            // The probe transfers delegate ownership to the inference coordinator.
                            @Suppress("MissingUseCall") val delegate = ClassifierFactory(assets).create(mode, model)
                            // The coordinator owns the returned wrapper and closes it on its worker thread.
                            @Suppress("MissingUseCall") val engine = probe.track(delegate)
                            engine
                        },
                    )
                    .also { store.put("game", it) }
            }
        try {
            withContext(Dispatchers.Main) { vm.setGameMode(GameMode.DIFFICULT) }
            withTimeout(LOAD_MS) { vm.state.first { !it.isLoading } }
            val beganAt = SystemClock.elapsedRealtime()
            withContext(Dispatchers.Main) {
                vm.setResumed(true)
                vm.playAgain()
                vm.startRound()
                vm.begin(20f, 20f)
            }
            repeat(INPUT_POINTS) { index ->
                delay(POINT_INTERVAL_MS)
                withContext(Dispatchers.Main) { vm.point(x = 30f + index * 5, y = 100f + index % 20 * 10) }
            }
            val input =
                withContext(Dispatchers.Main) {
                    vm.finish()
                    SamplingInput(
                        beganAtMs = beganAt,
                        endedAtMs = SystemClock.elapsedRealtime(),
                        finalRevision = vm.state.value.drawingRevision,
                    )
                }
            val settled =
                withTimeout(LOAD_MS) {
                    vm.state.first { it.phase != GamePhase.Drawing || it.lastAcceptedRevision == input.finalRevision }
                }
            probe.assertSampling(settled, input)
            val finalCount = probe.starts.size
            delay(UNCHANGED_WAIT_MS)
            assertEquals("Unchanged ink must not launch more inference", finalCount, probe.starts.size)
        } finally {
            // Synchronous teardown still runs if the test coroutine has been cancelled.
            InstrumentationRegistry.getInstrumentation().runOnMainSync { store.clear() }
        }
    }

    private companion object {
        const val LOAD_MS = 10_000L
        const val INPUT_POINTS = 100
        const val POINT_INTERVAL_MS = 20L
        const val UNCHANGED_WAIT_MS = 500L
    }
}

private data class SamplingInput(val beganAtMs: Long, val endedAtMs: Long, val finalRevision: Long)

/** Observes the real delegate without imposing a device-specific analyses-per-second minimum. */
private class RealSamplingProbe {
    val starts = CopyOnWriteArrayList<Long>()
    private val durations = CopyOnWriteArrayList<Long>()
    private val inFlight = AtomicInteger(0)
    private val maximumInFlight = AtomicInteger(0)

    // InferenceCoordinator closes this wrapper, which owns and closes its real native delegate.
    @Suppress("MissingUseCall")
    fun track(delegate: AnalysisEngine): AnalysisEngine =
        object : AnalysisEngine {
            override val info = delegate.info

            override suspend fun analyze(request: AnalysisRequest): AnalysisResult {
                assertNotEquals(Looper.getMainLooper(), Looper.myLooper())
                val beganAt = SystemClock.elapsedRealtime()
                val active = inFlight.incrementAndGet()
                maximumInFlight.updateAndGet { previous -> maxOf(a = previous, b = active) }
                starts.add(beganAt)
                return try {
                    delegate.analyze(request)
                } finally {
                    durations.add(SystemClock.elapsedRealtime() - beganAt)
                    inFlight.decrementAndGet()
                }
            }

            override fun close() {
                assertNotEquals(Looper.getMainLooper(), Looper.myLooper())
                assertEquals(0, inFlight.get())
                delegate.close()
            }
        }

    fun assertSampling(state: GameState, input: SamplingInput) {
        assertEquals(1, maximumInFlight.get())
        assertTrue(
            "Inference must start while input is still changing; starts=$starts",
            starts.any {
                it >= input.beganAtMs && it < input.endedAtMs
            },
        )
        when (state.phase) {
            GamePhase.Drawing -> {
                assertTrue("Later input must produce another analysis", starts.size >= MIN_PROGRESS_SAMPLES)
                assertEquals("Latest ink must settle", input.finalRevision, state.lastAcceptedRevision)
            }
            GamePhase.Recognized,
            GamePhase.CheatingDetected -> {
                assertTrue(starts.isNotEmpty())
            }
            GamePhase.WaitingToDraw,
            GamePhase.Skipped,
            GamePhase.TurnFailed,
            GamePhase.GameComplete -> {
                error("Unexpected phase after the final stroke: ${state.phase}")
            }
        }
        starts.zipWithNext().forEach { (earlier, later) ->
            assertTrue("Sample interval too short: ${later - earlier} ms", later - earlier >= MIN_SAMPLE_GAP_MS)
        }
        Log.i(
            "KritzelGuessDiagnostic",
            "calls=${starts.size}; analysisDurationsMs=$durations; " +
                "maxInFlight=${maximumInFlight.get()}; " +
                "latestAcceptedRevision=${state.lastAcceptedRevision}; thread=worker",
        )
    }

    private companion object {
        const val MIN_PROGRESS_SAMPLES = 2
        const val MIN_SAMPLE_GAP_MS = 130L
    }
}
