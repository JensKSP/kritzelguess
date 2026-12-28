/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui

import android.content.pm.ActivityInfo
import android.content.res.Configuration
import android.graphics.Bitmap
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.height
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.width
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModelStore
import de.koehlerspeyer.games.kritzelguess.MainActivity
import de.koehlerspeyer.games.kritzelguess.data.LabelCatalog
import de.koehlerspeyer.games.kritzelguess.game.GameConfig
import de.koehlerspeyer.games.kritzelguess.game.GameMode
import de.koehlerspeyer.games.kritzelguess.game.GameViewModel
import de.koehlerspeyer.games.kritzelguess.game.MonotonicClock
import de.koehlerspeyer.games.kritzelguess.ml.AnalysisEngine
import de.koehlerspeyer.games.kritzelguess.ml.AnalysisRequest
import de.koehlerspeyer.games.kritzelguess.ml.AnalysisResult
import de.koehlerspeyer.games.kritzelguess.ml.ClassifierInfo
import de.koehlerspeyer.games.kritzelguess.ml.Prediction
import de.koehlerspeyer.games.kritzelguess.ml.WritingDetection
import de.koehlerspeyer.games.kritzelguess.ui.theme.KritzelGuessTheme
import java.io.File
import java.util.concurrent.atomic.AtomicLong
import java.util.concurrent.atomic.AtomicReference
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

private const val LARGE_SCREEN_SMALLEST_WIDTH_DP = 600

class GuessFeedbackTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()
    private val store = ViewModelStore()
    private var initialOrientation: Int? = null

    @After
    fun releaseViewModel() {
        compose.runOnIdle {
            store.clear()
            initialOrientation?.let { compose.activity.requestedOrientation = it }
        }
    }

    @Test fun portraitBannerAllowsDrawing() = verifyUninterruptedDrawing(landscape = false)

    @Test fun landscapeBannerAllowsDrawing() = verifyUninterruptedDrawing(landscape = true)

    private fun verifyUninterruptedDrawing(landscape: Boolean) {
        if (landscape) useLandscapeWindow()
        val now = AtomicLong(0)
        val prediction = AtomicReference("dog")
        val vm = prepareGame(landscape, now, prediction)
        val canvas = compose.onNodeWithTag("drawing_canvas")
        val panel = compose.onNodeWithTag("robot")
        val canvasBounds = canvas.fetchSemanticsNode().boundsInRoot
        val panelBounds = panel.fetchSemanticsNode().boundsInRoot
        val inkWidth = if (landscape) (panelBounds.left - canvasBounds.left) / 2 else canvasBounds.width
        canvas.performTouchInput {
            down(Offset(x = inkWidth * .15f, y = height * .55f))
            moveTo(Offset(x = inkWidth * .25f, y = height * .55f))
        }
        compose.runOnIdle {
            assertTrue(vm.document.hasActiveStroke)
            now.set(5000)
        }
        compose.waitUntil(5000) { vm.state.value.guessAttempts == 1 }
        compose.mainClock.advanceTimeBy(400)
        robotWords().assertTextEquals("Dog?")
        compose.onNodeWithTag("wrong_guess_label").assertTextEquals("Dog")
        compose.onNodeWithTag("wrong_guess_points").assertDoesNotExist()
        assertBannerAtEdge(landscape, canvasBounds, panelBounds)
        assertEquals(canvasBounds, canvas.fetchSemanticsNode().boundsInRoot)
        assertEquals(panelBounds, panel.fetchSemanticsNode().boundsInRoot)
        compose.mainClock.advanceTimeBy(2000)
        compose.onNodeWithTag("wrong_guess_overlay").assertDoesNotExist()
        compose.runOnIdle {
            assertTrue(vm.document.hasActiveStroke)
            prediction.set("great_wall_of_china")
            now.set(8000)
        }
        canvas.performTouchInput { moveTo(Offset(x = inkWidth * .35f, y = height * .55f)) }
        compose.waitUntil(5000) { vm.state.value.guessAttempts == 2 }
        compose.mainClock.advanceTimeBy(400)
        robotWords().assertTextEquals("The Great Wall of China?")
        compose.onNodeWithTag("wrong_guess_label").assertTextEquals("The Great Wall of China")
        val bannerBounds = assertBannerAtEdge(landscape, canvasBounds, panelBounds)
        assertEquals(canvasBounds, canvas.fetchSemanticsNode().boundsInRoot)
        assertEquals(panelBounds, panel.fetchSemanticsNode().boundsInRoot)
        compose.runOnIdle { assertTrue(vm.document.hasActiveStroke) }
        canvas.performTouchInput {
            moveTo(Offset(x = inkWidth * .45f, y = height * .55f))
            up()
        }
        compose.runOnIdle {
            assertFalse(vm.document.hasActiveStroke)
            val stroke = vm.document.snapshot().strokes.single()
            assertTrue(stroke.points.size >= 4)
            assertTrue(stroke.points.last().x > stroke.points.first().x)
            assertEquals(1467, vm.state.value.remainingScore)
        }
        drawUnderBanner(vm, canvasBounds, bannerBounds)
        captureFeedback(landscape)
        compose.mainClock.advanceTimeBy(2000)
        compose.onNodeWithTag("wrong_guess_overlay").assertDoesNotExist()
        assertEquals(canvasBounds, canvas.fetchSemanticsNode().boundsInRoot)
        assertEquals(panelBounds, panel.fetchSemanticsNode().boundsInRoot)
    }

    // With a guess in it, the bubble is a button and takes in its words.
    private fun robotWords() = compose.onNodeWithTag("robot_words", useUnmergedTree = true)

    private fun useLandscapeWindow() {
        // Large-screen Android versions may ignore orientation requests. The
        // synthetic layout below already has enough width there.
        if (compose.activity.resources.configuration.smallestScreenWidthDp >= LARGE_SCREEN_SMALLEST_WIDTH_DP) return
        // A landscape box inside a portrait phone is only ~400 dp wide. Its first
        // stroke then lands in Android's edge-navigation region, outside app input.
        compose.runOnIdle {
            initialOrientation = compose.activity.requestedOrientation
            compose.activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE
        }
        compose.waitUntil(5000) {
            compose.activity.resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
        }
        compose.waitForIdle()
    }

    private fun prepareGame(landscape: Boolean, now: AtomicLong, prediction: AtomicReference<String>): GameViewModel {
        // InferenceCoordinator closes this engine when @After clears the ViewModelStore.
        @Suppress("MissingUseCall")
        val engine =
            object : AnalysisEngine {
                override val info = ClassifierInfo(LabelCatalog.parse("cat\ndog\ngreat_wall_of_china"), false)

                override suspend fun analyze(request: AnalysisRequest) =
                    AnalysisResult(listOf(Prediction(prediction.get(), .9f)), WritingDetection.Unavailable)

                override fun close() = Unit
            }
        lateinit var vm: GameViewModel
        compose.runOnIdle {
            vm = GameViewModel(GameConfig(targetAllowlist = setOf("cat")), MonotonicClock(now::get), { _, _ -> engine })
            store.put("game", vm)
            compose.activity.setContent {
                KritzelGuessTheme {
                    // Exercise both responsive layouts even on tablets that ignore orientation requests.
                    BoxWithConstraints(Modifier.fillMaxSize()) {
                        val width = if (landscape) maxWidth else minOf(a = maxWidth, b = maxHeight * .6f)
                        val height = if (landscape) minOf(a = maxHeight, b = maxWidth * .6f) else maxHeight
                        Box(Modifier.size(width, height).testTag("game_under_test")) {
                            GameScreen(
                                viewModel = vm,
                                highScores = emptyList(),
                                autoAdvanceSeconds = 0,
                                navigation = GameNavigation(onExit = {}, onHighScores = {}),
                            )
                        }
                    }
                }
            }
        }
        compose.runOnIdle { vm.setGameMode(GameMode.DIFFICULT) }
        compose.waitUntil(5000) { !vm.state.value.isLoading }
        compose.runOnIdle {
            vm.setResumed(true)
            vm.playAgain()
        }
        compose.onNodeWithTag("start_round").performClick()
        compose.mainClock.advanceTimeBy(1800)
        compose.onNodeWithTag("prompt_flash").assertDoesNotExist()
        compose.mainClock.autoAdvance = false
        return vm
    }

    private fun drawUnderBanner(vm: GameViewModel, canvasBounds: Rect, bannerBounds: Rect) {
        val canvas = compose.onNodeWithTag("drawing_canvas")
        // A new gesture beginning under the visible banner must reach the canvas too.
        canvas.performTouchInput {
            val point = bannerBounds.center - canvasBounds.topLeft
            down(point)
            moveTo(point + Offset(20f, 20f))
            up()
        }
        compose.runOnIdle {
            assertEquals(2, vm.document.snapshot().strokes.size)
            assertFalse(vm.document.hasActiveStroke)
        }
    }

    private fun captureFeedback(landscape: Boolean) {
        val screenshot = compose.onNodeWithTag("game_under_test").captureToImage().asAndroidBitmap()
        val name = if (landscape) "guess-feedback-landscape.png" else "guess-feedback-portrait.png"
        File(compose.activity.getExternalFilesDir("test-screenshots"), name).outputStream().use {
            screenshot.compress(Bitmap.CompressFormat.PNG, 100, it)
        }
    }

    private fun assertBannerAtEdge(landscape: Boolean, canvasBounds: Rect, panelBounds: Rect): Rect {
        val banner = compose.onNodeWithTag("wrong_guess_overlay").assertIsDisplayed().fetchSemanticsNode().boundsInRoot
        val density = compose.activity.resources.displayMetrics.density
        with(compose.density) {
            assertTrue(
                "Banner must remain compact: $banner",
                banner.height <= 112.dp.roundToPx() && banner.width <= 360.dp.roundToPx(),
            )
        }
        if (landscape) {
            assertTrue("Banner must stay at the top edge", banner.top <= canvasBounds.top + 16 * density)
            assertTrue("Banner must leave the status panel accessible", banner.right < panelBounds.left)
        } else {
            val header = compose.onNodeWithTag("game_header_panel").fetchSemanticsNode().boundsInRoot
            assertTrue("Banner must sit just below the header", banner.top - header.bottom in 0f..8 * density)
            assertTrue("Banner must leave the drawing tools accessible", banner.bottom < panelBounds.top)
        }
        return banner
    }
}
