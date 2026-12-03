/*
 * Copyright (c) 2026 Jens Köhler <jens+turbodoodle@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package com.turbodoodle.game.ui

import android.graphics.Bitmap
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.lifecycle.ViewModelStore
import com.turbodoodle.game.MainActivity
import com.turbodoodle.game.data.LabelCatalog
import com.turbodoodle.game.game.*
import com.turbodoodle.game.ml.*
import com.turbodoodle.game.ui.theme.TurboDoodleTheme
import java.io.File
import java.util.concurrent.atomic.AtomicLong
import java.util.concurrent.atomic.AtomicReference
import org.junit.After
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test

class GuessFeedbackTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()
    private val store = ViewModelStore()

    @After
    fun releaseViewModel() {
        compose.runOnIdle { store.clear() }
    }

    @Test fun portraitGuessBannerStaysAtEdgeWhileDrawingContinues() = verifyUninterruptedDrawing(landscape = false)

    @Test fun landscapeGuessBannerStaysAtEdgeWhileDrawingContinues() = verifyUninterruptedDrawing(landscape = true)

    private fun verifyUninterruptedDrawing(landscape: Boolean) {
        val now = AtomicLong(0)
        val prediction = AtomicReference("dog")
        val engine =
            object : AnalysisEngine {
                override val info = ClassifierInfo(LabelCatalog.parse("cat\ndog\nThe Great Wall of China"), false)

                override suspend fun analyze(request: AnalysisRequest) =
                    AnalysisResult(listOf(Prediction(prediction.get(), .9f)), WritingDetection.Unavailable)

                override fun close() = Unit
            }
        lateinit var vm: GameViewModel
        compose.runOnIdle {
            vm = GameViewModel(GameConfig(targetAllowlist = setOf("cat")), MonotonicClock(now::get), { _, _ -> engine })
            store.put("game", vm)
            compose.activity.setContent {
                TurboDoodleTheme {
                    // Exercise both responsive layouts even on tablets that ignore orientation requests.
                    BoxWithConstraints(Modifier.fillMaxSize()) {
                        val width = if (landscape) maxWidth else minOf(maxWidth, maxHeight * .6f)
                        val height = if (landscape) minOf(maxHeight, maxWidth * .6f) else maxHeight
                        Box(Modifier.size(width, height).testTag("game_under_test")) {
                            GameScreen(vm, emptyList(), 0, {}, {})
                        }
                    }
                }
            }
        }
        compose.runOnIdle { vm.setGameMode(GameMode.DIFFICULT) }
        compose.waitUntil(5000) { !vm.state.value.loading }
        compose.runOnIdle {
            vm.setResumed(true)
            vm.playAgain()
        }
        compose.onNodeWithTag("start_round").performClick()
        compose.mainClock.advanceTimeBy(1800)
        compose.onNodeWithTag("prompt_flash").assertDoesNotExist()
        compose.mainClock.autoAdvance = false
        val canvas = compose.onNodeWithTag("drawing_canvas")
        val panel = compose.onNodeWithTag("guess_panel")
        val canvasBounds = canvas.fetchSemanticsNode().boundsInRoot
        val panelBounds = panel.fetchSemanticsNode().boundsInRoot
        val inkWidth = if (landscape) (panelBounds.left - canvasBounds.left) / 2 else canvasBounds.width
        canvas.performTouchInput {
            down(Offset(inkWidth * .15f, height * .55f))
            moveTo(Offset(inkWidth * .25f, height * .55f))
        }
        compose.runOnIdle {
            assertTrue(vm.document.hasActiveStroke)
            now.set(5000)
        }
        compose.waitUntil(5000) { vm.state.value.guessAttempts == 1 }
        compose.mainClock.advanceTimeBy(400)
        compose.onNodeWithTag("fullscreen_guess").assertTextEquals("dog")
        compose.onNodeWithTag("wrong_guess_label").assertTextEquals("dog")
        compose.onNodeWithTag("wrong_guess_points").assertTextEquals("−50 pts")
        assertBannerAtEdge(landscape, canvasBounds, panelBounds)
        assertEquals(canvasBounds, canvas.fetchSemanticsNode().boundsInRoot)
        assertEquals(panelBounds, panel.fetchSemanticsNode().boundsInRoot)
        compose.mainClock.advanceTimeBy(2000)
        compose.onNodeWithTag("wrong_guess_overlay").assertDoesNotExist()
        compose.runOnIdle {
            assertTrue(vm.document.hasActiveStroke)
            prediction.set("the great wall of china")
            now.set(8000)
        }
        canvas.performTouchInput { moveTo(Offset(inkWidth * .35f, height * .55f)) }
        compose.waitUntil(5000) { vm.state.value.guessAttempts == 2 }
        compose.mainClock.advanceTimeBy(400)
        compose.onNodeWithTag("fullscreen_guess").assertTextEquals("The Great Wall of China")
        compose.onNodeWithTag("wrong_guess_label").assertTextEquals("The Great Wall of China")
        val bannerBounds = assertBannerAtEdge(landscape, canvasBounds, panelBounds)
        assertEquals(canvasBounds, canvas.fetchSemanticsNode().boundsInRoot)
        assertEquals(panelBounds, panel.fetchSemanticsNode().boundsInRoot)
        compose.runOnIdle { assertTrue(vm.document.hasActiveStroke) }
        canvas.performTouchInput {
            moveTo(Offset(inkWidth * .45f, height * .55f))
            up()
        }
        compose.runOnIdle {
            assertFalse(vm.document.hasActiveStroke)
            val stroke = vm.document.snapshot().strokes.single()
            assertTrue(stroke.points.size >= 4)
            assertTrue(stroke.points.last().x > stroke.points.first().x)
            assertEquals(vm.state.value.roundMaximumScore - 100, vm.state.value.remainingScore)
        }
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
        val screenshot = compose.onNodeWithTag("game_under_test").captureToImage().asAndroidBitmap()
        val name = if (landscape) "guess-feedback-landscape.png" else "guess-feedback-portrait.png"
        File(compose.activity.getExternalFilesDir("test-screenshots"), name).outputStream().use {
            screenshot.compress(Bitmap.CompressFormat.PNG, 100, it)
        }
        compose.mainClock.advanceTimeBy(2000)
        compose.onNodeWithTag("wrong_guess_overlay").assertDoesNotExist()
        assertEquals(canvasBounds, canvas.fetchSemanticsNode().boundsInRoot)
        assertEquals(panelBounds, panel.fetchSemanticsNode().boundsInRoot)
    }

    private fun assertBannerAtEdge(landscape: Boolean, canvasBounds: Rect, panelBounds: Rect): Rect {
        val banner = compose.onNodeWithTag("wrong_guess_overlay").assertIsDisplayed().fetchSemanticsNode().boundsInRoot
        val density = compose.activity.resources.displayMetrics.density
        assertTrue("Banner must remain compact", banner.height <= 112 * density && banner.width <= 360 * density)
        if (landscape) {
            assertTrue("Banner must stay at the top edge", banner.top <= canvasBounds.top + 16 * density)
            assertTrue("Banner must leave the status panel accessible", banner.right < panelBounds.left)
        } else {
            val header = compose.onNodeWithTag("game_header_panel").fetchSemanticsNode().boundsInRoot
            assertTrue("Banner must sit just below the header", banner.top - header.bottom in 0f..(8 * density))
            assertTrue("Banner must leave the drawing tools accessible", banner.bottom < panelBounds.top)
        }
        return banner
    }
}
