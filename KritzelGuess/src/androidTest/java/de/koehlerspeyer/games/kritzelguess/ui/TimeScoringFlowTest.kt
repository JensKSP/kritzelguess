/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui

import androidx.activity.compose.setContent
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.lifecycle.ViewModelStore
import de.koehlerspeyer.games.kritzelguess.MainActivity
import de.koehlerspeyer.games.kritzelguess.data.HighScoreEntry
import de.koehlerspeyer.games.kritzelguess.data.HighScoreRepository
import de.koehlerspeyer.games.kritzelguess.data.LabelCatalog
import de.koehlerspeyer.games.kritzelguess.game.GameConfig
import de.koehlerspeyer.games.kritzelguess.game.GameMode
import de.koehlerspeyer.games.kritzelguess.game.GamePhase
import de.koehlerspeyer.games.kritzelguess.game.GameViewModel
import de.koehlerspeyer.games.kritzelguess.game.MonotonicClock
import de.koehlerspeyer.games.kritzelguess.ml.AnalysisEngine
import de.koehlerspeyer.games.kritzelguess.ml.AnalysisRequest
import de.koehlerspeyer.games.kritzelguess.ml.AnalysisResult
import de.koehlerspeyer.games.kritzelguess.ml.ClassifierInfo
import de.koehlerspeyer.games.kritzelguess.ml.Prediction
import de.koehlerspeyer.games.kritzelguess.ml.WritingDetection
import de.koehlerspeyer.games.kritzelguess.ui.theme.KritzelGuessTheme
import java.util.concurrent.atomic.AtomicLong
import java.util.concurrent.atomic.AtomicReference
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class TimeScoringFlowTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()
    private val store = ViewModelStore()

    @After
    fun release() {
        compose.runOnIdle { store.clear() }
        val preferences = compose.activity.getSharedPreferences(HighScoreRepository.PREFERENCES_NAME, 0)
        preferences.edit().clear().commit()
    }

    @Test
    fun soloAwardSavedUnchanged() {
        val now = AtomicLong(0)
        val prediction = AtomicReference<String?>(null)
        lateinit var vm: GameViewModel
        compose.runOnIdle {
            compose.activity
                .getSharedPreferences(HighScoreRepository.PREFERENCES_NAME, 0)
                .edit()
                .clear()
                .putBoolean("initialized", true)
                .commit()
            vm = createViewModel(now, prediction)
            store.put("game", vm)
            compose.activity.setContent { KritzelGuessTheme { KritzelGuessApp(vm) } }
        }
        compose.waitUntil(10_000) { !vm.state.value.isLoading }
        compose.runOnIdle {
            vm.setGameMode(GameMode.EASY)
            vm.setRoundDuration(120_000)
            vm.playAgain(listOf("Ada"))
        }
        compose.waitUntil(10_000) { vm.state.value.isRoundStartEnabled }
        compose.onNodeWithTag("fullscreen_points").assertTextEquals("500 pts")
        compose.onNodeWithTag("start_round").performClick()
        now.set(60_000)
        compose.waitUntil(5000) { vm.state.value.remainingScore == 250 }
        compose.onNodeWithTag("fullscreen_points").assertTextEquals("250 pts")
        now.set(120_000)
        compose.waitUntil(5000) { vm.state.value.phase == GamePhase.TurnFailed }
        compose.onNodeWithTag("round_points_awarded").assertTextEquals("+0 pts")
        compose.onNodeWithText("Next Round").performClick()
        compose.runOnIdle {
            assertEquals(2, vm.state.value.currentRound)
            assertEquals(GamePhase.Drawing, vm.state.value.phase)
            prediction.set(vm.state.value.target)
            now.set(180_000)
            vm.begin(100f, 100f)
            vm.point(200f, 200f)
            vm.finish()
        }
        compose.waitUntil(5000) { vm.state.value.phase == GamePhase.Recognized }
        compose.onNodeWithTag("round_points_awarded").assertTextEquals("+250 pts")
        compose.onNodeWithText("Next Round").performClick()
        now.set(300_000)
        compose.waitUntil(5000) { vm.state.value.phase == GamePhase.TurnFailed }
        compose.onNodeWithText("View Summary").performClick()
        compose.onNodeWithText("That’s a wrap!").assertIsDisplayed()
        compose.runOnIdle {
            assertEquals(listOf(0, 250, 0), vm.state.value.roundResults.map { it.points })
            val saved = HighScoreRepository(compose.activity).load().single()
            assertEquals("Ada", saved.name)
            assertEquals(250, saved.score)
        }
    }

    private fun createViewModel(now: AtomicLong, prediction: AtomicReference<String?>): GameViewModel =
        GameViewModel(
            GameConfig(),
            MonotonicClock(now::get),
            { _, _ ->
                // InferenceCoordinator owns the engine until ViewModelStore.clear() runs in @After.
                @Suppress("MissingUseCall")
                val engine =
                    object : AnalysisEngine {
                        override val info = ClassifierInfo(LabelCatalog.parse("cat\ndog\nfish"), false)

                        override suspend fun analyze(request: AnalysisRequest) =
                            AnalysisResult(
                                prediction.get()?.let { listOf(Prediction(it, .9f)) }.orEmpty(),
                                WritingDetection.Unavailable,
                            )

                        override fun close() = Unit
                    }
                engine
            },
        )

    @Test
    fun legacyScoresStaySeparate() {
        compose.runOnIdle {
            compose.activity.setContent {
                KritzelGuessTheme {
                    HighScoresDialog(
                        entries = listOf(HighScoreEntry("New champion", 2500)),
                        legacyEntries = listOf(HighScoreEntry("Old champion", 4300)),
                        twoColumns = false,
                        onClose = {},
                    )
                }
            }
        }
        compose.onNodeWithText("New champion").assertIsDisplayed()
        compose.onNodeWithText("Old champion").assertDoesNotExist()
        compose.onNodeWithText("Previous scores").performClick()
        compose.onNodeWithText("Old champion").assertIsDisplayed()
        compose.onNodeWithText("New champion").assertDoesNotExist()
        compose.onNodeWithText("Current scores").performClick()
        compose.onNodeWithText("New champion").assertIsDisplayed()
    }
}
