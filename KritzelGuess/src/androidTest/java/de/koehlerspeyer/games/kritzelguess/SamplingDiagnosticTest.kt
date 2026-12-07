/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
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
import de.koehlerspeyer.games.kritzelguess.game.GameViewModel
import de.koehlerspeyer.games.kritzelguess.game.MonotonicClock
import de.koehlerspeyer.games.kritzelguess.ml.AnalysisEngine
import de.koehlerspeyer.games.kritzelguess.ml.AnalysisRequest
import de.koehlerspeyer.games.kritzelguess.ml.AnalysisResult
import de.koehlerspeyer.games.kritzelguess.ml.ClassifierFactory
import java.util.concurrent.CopyOnWriteArrayList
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
        val times = CopyOnWriteArrayList<Long>()
        var inFlight = 0
        var maximumInFlight = 0
        val store = ViewModelStore()
        val vm =
            withContext(Dispatchers.Main) {
                GameViewModel(
                        GameConfig(threshold = .99f),
                        MonotonicClock { SystemClock.elapsedRealtime() },
                        { mode, model ->
                            assertNotEquals(Looper.getMainLooper(), Looper.myLooper())
                            // The returned wrapper owns the delegate; InferenceCoordinator closes the wrapper.
                            @Suppress("MissingUseCall") val delegate = ClassifierFactory(assets).create(mode, model)
                            @Suppress("MissingUseCall")
                            val engine =
                                object : AnalysisEngine {
                                    override val info = delegate.info

                                    override suspend fun analyze(request: AnalysisRequest): AnalysisResult {
                                        assertNotEquals(Looper.getMainLooper(), Looper.myLooper())
                                        inFlight++
                                        maximumInFlight = maxOf(a = maximumInFlight, b = inFlight)
                                        times.add(SystemClock.elapsedRealtime())
                                        return try {
                                            delegate.analyze(request)
                                        } finally {
                                            inFlight--
                                        }
                                    }

                                    override fun close() {
                                        assertEquals(0, inFlight)
                                        delegate.close()
                                    }
                                }
                            engine
                        },
                    )
                    .also { store.put("game", it) }
            }
        try {
            withContext(Dispatchers.Main) { vm.setGameMode(GameMode.DIFFICULT) }
            withTimeout(10_000) { vm.state.first { !it.isLoading } }
            withContext(Dispatchers.Main) {
                vm.setResumed(true)
                vm.playAgain()
                vm.startRound()
                vm.begin(20f, 20f)
            }
            repeat(100) { index ->
                delay(20)
                withContext(Dispatchers.Main) { vm.point(x = 30f + index * 5, y = 100f + index % 20 * 10) }
            }
            val finalRevision =
                withContext(Dispatchers.Main) {
                    vm.finish()
                    vm.state.value.drawingRevision
                }
            val settled =
                withTimeout(10_000) {
                    vm.state.first { it.phase != GamePhase.Drawing || it.lastAcceptedRevision == finalRevision }
                }
            assertSamplingCadence(times, settled.phase, maximumInFlight)
            val finalCount = times.size
            delay(500)
            assertEquals(finalCount, times.size)
        } finally {
            // Synchronous teardown still runs if the test coroutine has been cancelled.
            InstrumentationRegistry.getInstrumentation().runOnMainSync { store.clear() }
        }
    }

    private fun assertSamplingCadence(times: List<Long>, phase: GamePhase, maximumInFlight: Int) {
        assertEquals(1, maximumInFlight)
        val minimumSamples =
            when (phase) {
                GamePhase.Drawing -> 8
                GamePhase.Recognized,
                GamePhase.CheatingDetected -> 1
                GamePhase.WaitingToDraw,
                GamePhase.Skipped,
                GamePhase.TurnFailed,
                GamePhase.GameComplete -> error("Unexpected phase after the final stroke: $phase")
            }
        assertTrue("Expected bounded sampling, calls=${times.size}", times.size in minimumSamples..22)
        times.zipWithNext().forEach { (a, b) -> assertTrue("Sample interval too short", b - a >= 130) }
        val spanSeconds = (times.last() - times.first()) / 1000.0
        val rate = if (spanSeconds > 0) (times.size - 1) / spanSeconds else 0.0
        Log.i(
            "KritzelGuessDiagnostic",
            "calls=${times.size}; analysesPerSecond=$rate; maxInFlight=$maximumInFlight; render=512x512; thread=worker",
        )
    }
}
