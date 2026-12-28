/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui

import androidx.activity.compose.setContent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.core.content.edit
import androidx.lifecycle.ViewModelStore
import de.koehlerspeyer.games.kritzelguess.MainActivity
import de.koehlerspeyer.games.kritzelguess.data.HighScoreEntry
import de.koehlerspeyer.games.kritzelguess.data.HighScoreRepository
import de.koehlerspeyer.games.kritzelguess.data.HighScoreTable
import de.koehlerspeyer.games.kritzelguess.data.LabelCatalog
import de.koehlerspeyer.games.kritzelguess.data.PlayPreferences
import de.koehlerspeyer.games.kritzelguess.game.GameConfig
import de.koehlerspeyer.games.kritzelguess.game.GameFormat
import de.koehlerspeyer.games.kritzelguess.game.GameMode
import de.koehlerspeyer.games.kritzelguess.game.GamePhase
import de.koehlerspeyer.games.kritzelguess.game.GameViewModel
import de.koehlerspeyer.games.kritzelguess.game.MonotonicClock
import de.koehlerspeyer.games.kritzelguess.ml.AnalysisEngine
import de.koehlerspeyer.games.kritzelguess.ml.AnalysisRequest
import de.koehlerspeyer.games.kritzelguess.ml.AnalysisResult
import de.koehlerspeyer.games.kritzelguess.ml.ClassifierInfo
import de.koehlerspeyer.games.kritzelguess.ml.DrawingDifficulty
import de.koehlerspeyer.games.kritzelguess.ml.Prediction
import de.koehlerspeyer.games.kritzelguess.ml.WritingDetection
import de.koehlerspeyer.games.kritzelguess.openQuickGame
import de.koehlerspeyer.games.kritzelguess.ui.theme.KritzelGuessTheme
import java.util.concurrent.atomic.AtomicLong
import java.util.concurrent.atomic.AtomicReference
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Rule
import org.junit.Test

class TimeScoringFlowTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()
    private val store = ViewModelStore()

    @After
    fun release() {
        compose.runOnIdle { store.clear() }
        compose.activity.getSharedPreferences(PlayPreferences.PREFERENCES_NAME, 0).edit(commit = true) { clear() }
        val preferences = compose.activity.getSharedPreferences(HighScoreRepository.PREFERENCES_NAME, 0)
        preferences.edit().clear().commit()
    }

    @Test
    fun soloAwardSavedUnchanged() {
        val now = AtomicLong(0)
        val prediction = AtomicReference<String?>(null)
        compose.runOnIdle {
            compose.activity
                .getSharedPreferences(HighScoreRepository.PREFERENCES_NAME, 0)
                .edit()
                .clear()
                .putBoolean("initialized", true)
                .commit()
        }
        val vm = showGame(now, prediction)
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
        compose.waitForIdle()
        compose.runOnIdle {
            // The final round already earned this score before the summary is opened.
            assertEquals(250, HighScoreRepository(compose.activity).load().single().score)
        }
        compose.onNodeWithText("View Summary").performClick()
        compose.onNodeWithText("That’s a wrap!").assertIsDisplayed()
        compose.runOnIdle {
            assertEquals(listOf(0, 250, 0), vm.state.value.roundResults.map { it.points })
            val saved = HighScoreRepository(compose.activity).load().single()
            assertEquals("Ada", saved.name)
            assertEquals(250, saved.score)
        }
    }

    @Test
    fun streakContinuesPastCatalogue() {
        val now = AtomicLong(0)
        val prediction = AtomicReference<String?>(null)
        val medium = DrawingDifficulty.MEDIUM
        val vm = showGame(now, prediction)
        val pointsScores = HighScoreRepository(compose.activity).load()
        val streakScores = HighScoreRepository(compose.activity, medium)
        val before = streakScores.load()
        compose.openQuickGame(QuickGame.STREAK)
        compose.onNodeWithTag("mode_increasing").assertDoesNotExist()
        compose.onNodeWithTag("mode_medium").performScrollTo().performClick()
        compose.onNodeWithTag("player_count_1").assertDoesNotExist()
        compose.onNodeWithTag("confirm_difficulty").performClick()
        compose.waitUntil(10_000) { vm.state.value.isRoundStartEnabled }
        compose.onNodeWithTag("start_round").performClick()
        val targets = mutableListOf<String>()
        repeat(4) { index ->
            compose.runOnIdle {
                val state = vm.state.value
                assertEquals(medium, state.selectedModel)
                targets += state.target
                prediction.set(state.target)
                now.addAndGet(state.firstGuessDelayMs + index * 1000)
                vm.begin(100f, 100f)
                vm.point(200f, 200f)
                vm.finish()
            }
            compose.waitUntil(5000) { vm.state.value.phase == GamePhase.Recognized }
            compose.onNodeWithTag("fullscreen_points").assertTextEquals("Drawings recognized: ${index + 1}")
            compose.onNodeWithText("Next Round").performClick()
        }
        assertEquals(3, targets.take(3).distinct().size)
        assertNotEquals(targets[2], targets[3])
        now.addAndGet(vm.state.value.roundDurationMs)
        compose.waitUntil(5000) { vm.state.value.phase == GamePhase.TurnFailed }
        val expected = compose.runOnIdle {
            val state = vm.state.value
            HighScoreTable.insert(
                entries = before,
                name = state.players.single(),
                score = 4,
                details = HighScoreTable.details(state.roundResults),
            )
        }
        compose.runOnIdle { assertEquals(expected, streakScores.load()) }
        compose.onNodeWithText("View Summary").performClick()
        compose.onNodeWithText("Drawings recognized: 4").assertIsDisplayed()
        compose.runOnIdle {
            assertEquals(expected, streakScores.load())
            assertEquals(pointsScores, HighScoreRepository(compose.activity).load())
        }
        compose.onNodeWithText("Play Again").performScrollTo().performClick()
        compose.onNodeWithTag("mode_medium").assertIsSelected()
        compose.onNodeWithTag("confirm_difficulty").performClick()
        compose.onNodeWithTag("fullscreen_points").assertTextEquals("Drawings recognized: 0")
    }

    private fun showGame(now: AtomicLong, prediction: AtomicReference<String?>): GameViewModel {
        val vm = compose.runOnIdle {
            createViewModel(now, prediction).also { game ->
                store.put("game", game)
                compose.activity.setContent { KritzelGuessTheme { KritzelGuessApp(game) } }
            }
        }
        compose.waitUntil(10_000) { !vm.state.value.isLoading }
        return vm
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

    // Only the Points challenge has scores from before the time counted.
    @Test
    fun otherGameShowsItsOwnScores() {
        var mode by mutableStateOf<GameMode?>(null)
        var isLoading by mutableStateOf(false)
        compose.runOnIdle {
            compose.activity.setContent {
                KritzelGuessTheme {
                    HighScoresDialog(
                        entries = listOf(HighScoreEntry(if (mode == null) "Points champion" else "Streak champion", 9)),
                        legacyEntries = listOfNotNull(HighScoreEntry("Old champion", 4300).takeIf { mode == null }),
                        streakMode = mode,
                        formats =
                            ScoreFormats(isEnabled = !isLoading) {
                                mode = GameMode.EASY.takeIf { _ -> it == GameFormat.ALL_YOU_CAN_DRAW }
                            },
                        onClose = {},
                    )
                }
            }
        }
        compose.onNodeWithText("Previous scores").performClick()
        compose.onNodeWithText("Old champion").assertIsDisplayed()
        compose.onNodeWithTag("format_all_you_can_draw").performClick()
        compose.onNodeWithText("Streak champion").assertIsDisplayed()
        // A game that is loading keeps the format it was started with.
        compose.runOnIdle { isLoading = true }
        compose.onNodeWithTag("format_points_challenge").assertIsNotEnabled().performClick()
        compose.onNodeWithText("Streak champion").assertIsDisplayed()
        compose.runOnIdle { isLoading = false }
        compose.onNodeWithTag("format_points_challenge").performClick()
        compose.onNodeWithText("Points champion").assertIsDisplayed()
    }
}
