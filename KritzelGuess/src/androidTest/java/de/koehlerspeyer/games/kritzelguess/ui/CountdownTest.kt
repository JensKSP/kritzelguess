/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui

import android.content.Context
import android.os.SystemClock
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.lifecycle.ViewModelStore
import androidx.test.platform.app.InstrumentationRegistry
import de.koehlerspeyer.games.kritzelguess.R
import de.koehlerspeyer.games.kritzelguess.data.LabelCatalog
import de.koehlerspeyer.games.kritzelguess.game.AppRoute
import de.koehlerspeyer.games.kritzelguess.game.GameConfig
import de.koehlerspeyer.games.kritzelguess.game.GamePhase
import de.koehlerspeyer.games.kritzelguess.game.GameState
import de.koehlerspeyer.games.kritzelguess.game.GameViewModel
import de.koehlerspeyer.games.kritzelguess.game.MonotonicClock
import de.koehlerspeyer.games.kritzelguess.game.RoundOutcome
import de.koehlerspeyer.games.kritzelguess.game.RoundTransitions
import de.koehlerspeyer.games.kritzelguess.ml.AnalysisEngine
import de.koehlerspeyer.games.kritzelguess.ml.AnalysisRequest
import de.koehlerspeyer.games.kritzelguess.ml.AnalysisResult
import de.koehlerspeyer.games.kritzelguess.ml.ClassifierInfo
import de.koehlerspeyer.games.kritzelguess.ml.WritingDetection
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test

/** The last seconds of a round on the real clock: faster music, ticks with haptics, and their stop rules. */
class CountdownTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun countdownPausesAndEnds() {
        var music: GameMusicController? = null
        // The music effect closes the controller when the composition ends.
        @Suppress("MissingUseCall")
        val createMusic = { context: Context -> GameMusicController(context).also { music = it } }
        val haptics = CountingHaptics()
        val store = ViewModelStore()
        val game = compose.runOnIdle { testGame().also { store.put("game", it) } }
        // The round has 7.5 s left: the loop hurries at once, and the ticks start in 2.5 s.
        var state by mutableStateOf(drawing(startedAt = SystemClock.elapsedRealtime() - 22_500, accumulated = 0))
        try {
            compose.setContent {
                CompositionLocalProvider(LocalHapticFeedback provides haptics) {
                    rememberGameMusicEffect(
                        gameViewModel = game,
                        state = state,
                        isMusicEnabled = true,
                        createMusic = createMusic,
                    )
                }
            }
            compose.waitUntil(TIMEOUT_MS) { compose.runOnIdle { music?.currentLoopSpeed == MUSIC_RUSH_SPEED } }
            compose.waitUntil(TIMEOUT_MS) { compose.runOnIdle { haptics.count >= 2 } }
            val beforePause = compose.runOnIdle {
                val now = SystemClock.elapsedRealtime()
                state = state.copy(isPaused = true, startedAtMillis = null, accumulatedMs = elapsed(state, now))
                haptics.count
            }
            compose.runOnIdle { assertNull(music?.currentLoopResource) }
            // Nothing ticks while the game is paused, and the ticks already played do not repeat after it.
            SystemClock.sleep(PAUSE_MS)
            compose.runOnIdle {
                assertEquals(beforePause, haptics.count)
                assertEquals(beforePause.toLong(), music?.tickStartCount)
                state = state.copy(isPaused = false, startedAtMillis = SystemClock.elapsedRealtime())
            }
            compose.waitUntil(TIMEOUT_MS) { compose.runOnIdle { music?.currentLoopSpeed == MUSIC_RUSH_SPEED } }
            compose.waitUntil(TIMEOUT_MS) { compose.runOnIdle { haptics.count > beforePause } }
            // Recognition ends the countdown at once: its cue plays, and no later tick or haptic follows.
            val beforeResult = compose.runOnIdle {
                state = RoundTransitions.finish(state, RoundOutcome.RECOGNIZED, SystemClock.elapsedRealtime())
                haptics.count
            }
            compose.runOnIdle {
                assertEquals(R.raw.round_success, music?.currentCueResource)
                assertNull(music?.currentLoopResource)
            }
            SystemClock.sleep(AFTER_RESULT_MS)
            compose.runOnIdle {
                assertEquals(beforeResult, haptics.count)
                assertEquals(beforeResult.toLong(), music?.tickStartCount)
            }
        } finally {
            compose.runOnIdle { store.clear() }
        }
    }

    @Test
    fun clockAnnouncesRunningOut() {
        val runningOut =
            InstrumentationRegistry.getInstrumentation().targetContext.getString(R.string.timer_running_out)
        var state by
            mutableStateOf(
                GameState(
                    route = AppRoute.Game,
                    phase = GamePhase.Drawing,
                    isPaused = false,
                    roundTimeLeftMs = 6_000,
                ),
            )
        compose.setContent { RoundClock(state) }
        val description = SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, runningOut)
        val noDescription = SemanticsMatcher.keyNotDefined(SemanticsProperties.StateDescription)
        val silent = SemanticsMatcher.keyNotDefined(SemanticsProperties.ContentDescription)
        // The warning is announced from its own polite live region, which only changes when the last seconds begin.
        val warning = compose.onNodeWithTag("timer_warning")
        warning.assert(SemanticsMatcher.expectValue(SemanticsProperties.LiveRegion, LiveRegionMode.Polite))
        compose.onNodeWithTag("timer").assert(noDescription)
        warning.assert(silent)
        state = state.copy(roundTimeLeftMs = 3_000)
        compose.onNodeWithTag("timer").assert(description)
        warning.assert(hasContentDescription(runningOut))
        state = state.copy(phase = GamePhase.Recognized)
        compose.onNodeWithTag("timer").assert(noDescription)
        warning.assert(silent)
    }

    @Test
    fun restoredTickStaysInItsRound() {
        val played = mutableListOf<Pair<String, Int>>()
        val tester = StateRestorationTester(compose)
        // Plain variables: the restored composition reads the next round, as when a nearby match moved on meanwhile.
        var round = "1/1"
        // Each first tick is due well after its setup, so a loaded device still has time to compose and restore.
        var deadline = SystemClock.elapsedRealtime() + 1_600
        tester.setContent {
            CountdownTicksEffect(deadlineMs = deadline, roundKey = round) { tick ->
                played += round to tick.secondsLeft
            }
        }
        compose.waitUntil(TIMEOUT_MS) { compose.runOnIdle { "1/1" to 1 in played } }
        round = "1/2"
        deadline = SystemClock.elapsedRealtime() + 5_700
        tester.emulateSavedInstanceStateRestore()
        // The saved last tick of round 1 does not silence round 2.
        compose.waitUntil(TIMEOUT_MS) { compose.runOnIdle { "1/2" to 5 in played } }
    }

    @Test
    fun tickDueWhileStartingSounds() {
        val played = mutableListOf<Int>()
        // Frames come only when this test advances the clock, so the wait for fresh state takes as long as it allows.
        compose.mainClock.autoAdvance = false
        compose.setContent {
            // The four-second tick falls due 150 ms after the countdown starts, while it waits for fresh state. The
            // margin
            // leaves a slow device time to start the effect before the tick is due.
            val deadline = remember { SystemClock.elapsedRealtime() + 4_150 }
            CountdownTicksEffect(deadlineMs = deadline, roundKey = "1/1") { tick -> played += tick.secondsLeft }
        }
        Thread.sleep(FRESH_STATE_WAIT_MS)
        val giveUpAt = SystemClock.elapsedRealtime() + TIMEOUT_MS
        while (compose.runOnIdle { played.isEmpty() } && SystemClock.elapsedRealtime() < giveUpAt) {
            compose.mainClock.advanceTimeByFrame()
            Thread.sleep(FRAME_PAUSE_MS)
        }
        // It was still to come when the countdown started, and only about 0.1 s late, so it sounds rather than counting
        // as played.
        compose.runOnIdle { assertEquals(4, played.firstOrNull()) }
    }

    private fun drawing(startedAt: Long, accumulated: Long) =
        GameState(
            route = AppRoute.Game,
            phase = GamePhase.Drawing,
            isPaused = false,
            startedAtMillis = startedAt,
            accumulatedMs = accumulated,
            roundDurationMs = 30_000,
        )

    private fun elapsed(state: GameState, now: Long) = RoundTransitions.elapsed(state, now)

    private class CountingHaptics : HapticFeedback {
        var count = 0

        override fun performHapticFeedback(hapticFeedbackType: HapticFeedbackType) {
            count++
        }
    }

    private companion object {
        const val TIMEOUT_MS = 10_000L
        const val FRESH_STATE_WAIT_MS = 200L
        const val FRAME_PAUSE_MS = 20L
        const val PAUSE_MS = 1_500L

        /** Longer than the rest of the countdown would have taken. */
        const val AFTER_RESULT_MS = 4_000L

        // InferenceCoordinator closes this engine when the ViewModelStore is cleared.
        @Suppress("MissingUseCall")
        fun testGame(): GameViewModel {
            val engine =
                object : AnalysisEngine {
                    override val info = ClassifierInfo(LabelCatalog.parse("cat"), false)

                    override suspend fun analyze(request: AnalysisRequest) =
                        AnalysisResult(emptyList(), WritingDetection.Unavailable)

                    override fun close() = Unit
                }
            return GameViewModel(GameConfig(), MonotonicClock(SystemClock::elapsedRealtime), { _, _ -> engine })
        }
    }
}
