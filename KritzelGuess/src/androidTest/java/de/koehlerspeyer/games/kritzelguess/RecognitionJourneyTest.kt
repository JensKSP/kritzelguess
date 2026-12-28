/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess

import android.graphics.Bitmap
import android.os.SystemClock
import androidx.activity.compose.setContent
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import de.koehlerspeyer.games.kritzelguess.data.LabelCatalog
import de.koehlerspeyer.games.kritzelguess.drawing.DrawingSnapshot
import de.koehlerspeyer.games.kritzelguess.drawing.Stroke
import de.koehlerspeyer.games.kritzelguess.drawing.StrokePoint
import de.koehlerspeyer.games.kritzelguess.game.AppRoute
import de.koehlerspeyer.games.kritzelguess.game.GameConfig
import de.koehlerspeyer.games.kritzelguess.game.GamePhase
import de.koehlerspeyer.games.kritzelguess.game.GameViewModel
import de.koehlerspeyer.games.kritzelguess.game.MonotonicClock
import de.koehlerspeyer.games.kritzelguess.ml.AnalysisEngine
import de.koehlerspeyer.games.kritzelguess.ml.AnalysisRequest
import de.koehlerspeyer.games.kritzelguess.ml.AnalysisResult
import de.koehlerspeyer.games.kritzelguess.ml.ClassifierInfo
import de.koehlerspeyer.games.kritzelguess.ml.Prediction
import de.koehlerspeyer.games.kritzelguess.ml.WritingDetection
import de.koehlerspeyer.games.kritzelguess.ui.GameNavigation
import de.koehlerspeyer.games.kritzelguess.ui.GameScreen
import de.koehlerspeyer.games.kritzelguess.ui.theme.KritzelGuessTheme
import java.io.File
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

/** Controlled inference tests layout and input; real-model screenshot journeys test actual recognition separately. */
class RecognitionJourneyTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()
    private val store = ViewModelStore()

    @After
    fun release() {
        compose.runOnIdle { store.clear() }
    }

    @Test
    fun successKeepsTheDrawingVisible() {
        val game = showGame()
        compose.onNodeWithTag("start_round").performClick()
        compose.awaitDrawingPrompt()
        compose.waitUntil(5000) { visibleSystemBars() == 0 }
        val before = panelBounds()
        val area = DrawingTraceArea.read(game)
        val drawing = area.fit(testDrawing())
        val player = TouchReferencePlayer(paper = game.tracedPaper(), area = area)
        var hasSeenPartialStroke = false
        val started =
            player.play(
                drawing = drawing,
                onFrame = {
                    if (game.document.hasActiveStroke && game.document.snapshot().strokes.size < drawing.strokes.size) {
                        hasSeenPartialStroke = true
                    }
                },
                onProgress = {},
            )
        compose.waitUntil(5000) { game.state.value.phase == GamePhase.Recognized }
        compose.onNodeWithTag("recognized_result").assertIsDisplayed()
        compose.onAllNodes(isDialog()).assertCountEquals(0)
        assertEquals(before, panelBounds())
        assertTrue("Touch frames must expose partial ink to the model", hasSeenPartialStroke)
        assertTrue("Recognition must stop the remaining reference strokes", started < drawing.strokes.size)
        val actual = game.document.snapshot()
        area.verify(actual)
        val points = actual.strokes.first().points
        assertTrue(points.last().timestampMs - points.first().timestampMs >= 100)
        val playback = player.report()
        assertTrue(playback.getInt("deliveredFrames") > 2)
        val timings = playback.getJSONArray("strokes")
        assertTrue(timings.length() >= 2)
        assertTrue(
            timings.getJSONObject(1).getLong("downMs") - timings.getJSONObject(0).getLong("upMs") >=
                TouchReferencePlayer.PEN_LIFT_MS,
        )
        exampleFitsBetweenThePanels(before)
        compose.runOnIdle { game.home() }
        compose.waitForIdle()
        assertEquals("The game stays in full screen", 0, visibleSystemBars())
    }

    // One tap shows the example over the finished drawing, and another one the drawing again.
    private fun exampleFitsBetweenThePanels(panels: List<Rect>) {
        compose.onNodeWithTag("round_example").performClick()
        compose.waitUntil(5000) { compose.onAllNodes(hasTestTag("expected_doodle")).fetchSemanticsNodes().isNotEmpty() }
        compose.waitForIdle()
        val example = compose.onNodeWithTag("expected_doodle").assertIsDisplayed().fetchSemanticsNode().boundsInRoot
        assertTrue("$example is too small", example.width >= 120 * compose.density.density)
        // The first one is the paper itself.
        panels.drop(1).forEach { assertFalse("$example covers $it", example.overlaps(it)) }
        assertEquals(panels, panelBounds())
        val picture = compose.onRoot().captureToImage().asAndroidBitmap()
        File(compose.activity.getExternalFilesDir("test-screenshots"), "round-example.png").outputStream().use {
            picture.compress(Bitmap.CompressFormat.PNG, 100, it)
        }
        compose.onNodeWithTag("round_mine").performClick()
        compose.onNodeWithTag("expected_doodle").assertDoesNotExist()
    }

    private fun showGame(): GameViewModel {
        @Suppress("MissingUseCall") // The ViewModel owns and closes this controlled engine.
        val engine =
            object : AnalysisEngine {
                override val info = ClassifierInfo(LabelCatalog.parse("cat\ndog"), false)

                override suspend fun analyze(request: AnalysisRequest): AnalysisResult {
                    val label = if (request.drawing.strokes.size >= 2) "cat" else "dog"
                    return AnalysisResult(listOf(Prediction(label, .99f)), WritingDetection.Unavailable)
                }

                override fun close() = Unit
            }
        lateinit var game: GameViewModel
        compose.runOnIdle {
            game =
                GameViewModel(
                    GameConfig(targetAllowlist = setOf("cat"), firstGuessDelayMs = 0, guessIntervalMs = 150),
                    MonotonicClock(SystemClock::elapsedRealtime),
                    { _, _ -> engine },
                )
            store.put("game", game)
            compose.activity.setContent {
                val state by game.state.collectAsStateWithLifecycle()
                KritzelGuessTheme {
                    if (state.route == AppRoute.Game) {
                        GameScreen(
                            viewModel = game,
                            highScores = emptyList(),
                            autoAdvanceSeconds = 0,
                            navigation = GameNavigation(onExit = game::home, onHighScores = {}),
                        )
                    } else {
                        Text("Home")
                    }
                }
            }
        }
        compose.waitUntil(5000) { !game.state.value.isLoading }
        compose.runOnIdle {
            game.setResumed(true)
            game.playAgain()
        }
        return game
    }

    private fun panelBounds(): List<Rect> =
        listOf("drawing_canvas", "game_header_panel", "game_tools_panel", "game_side_panel").mapNotNull { tag ->
            compose.onAllNodes(hasTestTag(tag)).fetchSemanticsNodes().singleOrNull()?.boundsInRoot
        }

    private fun visibleSystemBars(): Int {
        val insets = ViewCompat.getRootWindowInsets(compose.activity.window.decorView)
        return listOf(WindowInsetsCompat.Type.statusBars(), WindowInsetsCompat.Type.navigationBars()).count {
            insets?.isVisible(it) == true
        }
    }

    private fun testDrawing(): DrawingSnapshot =
        DrawingSnapshot(
            strokes =
                // More strokes than the game needs time for until its second guess, which is the right one.
                (0..5).map { index ->
                    Stroke(
                        points =
                            listOf(
                                StrokePoint(x = 100f, y = 100f + index * 120, timestampMs = 0),
                                StrokePoint(x = 900f, y = 100f + index * 120, timestampMs = 0),
                            ),
                        width = 24f,
                    )
                },
            revision = 0,
            editEpoch = 0,
        )
}
