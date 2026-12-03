/*
 * Copyright (c) 2026 Jens Köhler <jens+turbodoodle@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package com.turbodoodle.game

import android.os.Looper
import android.os.SystemClock
import android.util.Log
import androidx.lifecycle.ViewModelStore
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.turbodoodle.game.game.*
import com.turbodoodle.game.ml.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SamplingDiagnosticTest {
    @Test
    fun realBitmapPipelineRunsSequentiallyOffMainAtSampledCadence() = runBlocking {
        val assets = InstrumentationRegistry.getInstrumentation().targetContext.assets
        val times = mutableListOf<Long>()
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
                            val delegate = ClassifierFactory(assets).create(mode, model)
                            object : AnalysisEngine {
                                override val info = delegate.info

                                override suspend fun analyze(request: AnalysisRequest): AnalysisResult {
                                    assertNotEquals(Looper.getMainLooper(), Looper.myLooper())
                                    inFlight++
                                    maximumInFlight = maxOf(maximumInFlight, inFlight)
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
                        },
                    )
                    .also { store.put("game", it) }
            }
        try {
            withContext(Dispatchers.Main) { vm.setGameMode(GameMode.DIFFICULT) }
            withTimeout(10000) { vm.state.first { !it.loading } }
            withContext(Dispatchers.Main) {
                vm.setResumed(true)
                vm.playAgain()
                vm.startRound()
                vm.begin(20f, 20f)
            }
            repeat(100) { index ->
                delay(20)
                withContext(Dispatchers.Main) { vm.point(30f + index * 5, 100f + index % 20 * 10) }
            }
            withContext(Dispatchers.Main) { vm.finish() }
            delay(250)
            assertEquals(1, maximumInFlight)
            assertTrue("Expected bounded sampling, calls=${times.size}", times.size in 8..22)
            times.zipWithNext().forEach { (a, b) -> assertTrue("Sample interval too short", b - a >= 130) }
            val span = (times.last() - times.first()) / 1000.0
            Log.i(
                "TurboDoodleDiagnostic",
                "calls=${times.size}; analysesPerSecond=${(times.size-1)/span}; maxInFlight=$maximumInFlight; render=512x512; thread=worker",
            )
            val finalCount = times.size
            delay(500)
            assertEquals(finalCount, times.size)
        } finally {
            withContext(Dispatchers.Main) { store.clear() }
        }
    }
}
