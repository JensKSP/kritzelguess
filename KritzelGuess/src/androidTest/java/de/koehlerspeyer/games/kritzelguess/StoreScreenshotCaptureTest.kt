/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess

import android.app.KeyguardManager
import android.graphics.Bitmap
import android.os.SystemClock
import android.view.WindowManager
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.isEnabled
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.lifecycle.ViewModelProvider
import androidx.test.espresso.Espresso.closeSoftKeyboard
import androidx.test.platform.app.InstrumentationRegistry
import de.koehlerspeyer.games.kritzelguess.game.GamePhase
import de.koehlerspeyer.games.kritzelguess.game.GameViewModel
import java.io.File
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.RuleChain

/** Opt-in captures of the actual English app, real reference ink and local ONNX recognition. */
class StoreScreenshotCaptureTest {
    private val compose = createAndroidComposeRule<MainActivity>()
    private var drawingCapture = JSONObject()
    private var drawingPanels = emptyMap<String, Rect>()
    @get:Rule
    val rules: RuleChain =
        RuleChain.outerRule(LocalE2eLocaleRule()).around(PlayTogetherAccessRule(isAllowed = true)).around(compose)

    @Test
    fun captureCurrentGame() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        assumeTrue(
            "Opt-in screenshot capture",
            InstrumentationRegistry.getArguments().getString("storeScreenshots") == "1",
        )
        check(instrumentation.targetContext.packageName.endsWith(".qa"))
        check(!compose.activity.getSystemService(KeyguardManager::class.java).isDeviceLocked)
        instrumentation.runOnMainSync {
            compose.activity.window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
        val game = ViewModelProvider(compose.activity)[GameViewModel::class.java]
        compose.waitUntil(LOAD_TIMEOUT_MS) {
            compose.onAllNodes(hasTestTag("play") and isEnabled()).fetchSemanticsNodes().isNotEmpty()
        }
        compose.activity.useTestAgeChecker()
        assertFalse(game.state.value.isDemo)
        capture("01-home")
        click("play", scroll = true)
        click("player_count_4")
        capture("02-pass-and-play")
        click("player_count_1")
        click("confirm_players")
        val target = captureDrawingRound(game)
        captureRecognition(game)
        val result = game.state.value.roundResults.last()
        val metadata =
            JSONObject()
                .put("target", target)
                .put("model", "ViTamin-S")
                .put("versionName", BuildConfig.VERSION_NAME)
                .put("versionCode", BuildConfig.VERSION_CODE)
                .put("points", result.points)
                .put("elapsedMs", result.elapsedMilliseconds)
                .put("package", instrumentation.targetContext.packageName)
                .put("drawingPlacement", drawingPlacement())
                .put("drawingCapture", drawingCapture)
        File(directory(), "capture.json").writeText(metadata.toString(2) + "\n")
        instrumentation.runOnMainSync { game.home() }
        text(R.string.all_you_can_draw)
        capture("05-all-you-can-draw")
        click("play_together", scroll = true)
        compose.waitUntil(LOAD_TIMEOUT_MS) {
            compose.onAllNodesWithTag("multiplayer_nickname").fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithTag("multiplayer_nickname").performTextReplacement("Player 1")
        closeSoftKeyboard()
        compose.onNodeWithTag("multiplayer_nickname").performScrollTo()
        capture("06-nearby-lobby")
        click("multiplayer_help")
        compose.onNodeWithTag("multiplayer_help_dialog").assertExists()
        click("multiplayer_help_close")
    }

    private fun drawingPlacement(): JSONObject =
        JSONObject(
            File(
                    InstrumentationRegistry.getInstrumentation().targetContext.filesDir,
                    "drawing-trace/placement.json",
                )
                .readText(),
        )

    private fun captureDrawingRound(game: GameViewModel): String {
        repeat(MAX_CAPTURE_ATTEMPTS) {
            compose.waitUntil(LOAD_TIMEOUT_MS) { game.state.value.isRoundStartEnabled }
            click("start_round")
            compose.waitUntil(LOAD_TIMEOUT_MS) { game.state.value.isDrawingEnabled }
            val target = game.state.value.target
            compose.awaitDrawingPrompt()
            drawingPanels = panelBounds()
            var isCaptured = false
            val strokes =
                LocalReferenceTrace.draw(
                    game = game,
                    target = target,
                    onFrame = { progress ->
                        if (!isCaptured && progress.elapsedMs >= DRAWING_CAPTURE_MS) {
                            isCaptured = capture("03-drawing") { game.state.value.phase == GamePhase.Drawing }
                            if (isCaptured) {
                                drawingCapture =
                                    JSONObject()
                                        .put("strokeIndex", progress.strokeIndex)
                                        .put("frameCount", progress.frameCount)
                                        .put("elapsedMs", progress.elapsedMs)
                                        .put("hasActiveStroke", game.document.hasActiveStroke)
                                        .put("visibleStrokes", game.document.snapshot().strokes.size)
                            }
                        }
                    },
                    onProgress = {},
                )
            assertTrue(strokes > 0)
            if (isCaptured) return target
            InstrumentationRegistry.getInstrumentation().runOnMainSync {
                game.home()
                game.playAgain(listOf("Player 1"))
            }
            compose.waitForIdle()
        }
        error("Recognition completed during every drawing capture; no drawing/result pair was saved")
    }

    private fun captureRecognition(game: GameViewModel) {
        compose.waitUntil(game.state.value.roundDurationMs + LOAD_TIMEOUT_MS) {
            game.state.value.phase == GamePhase.Recognized
        }
        compose.waitForIdle()
        assertEquals("Recognition must not grow panels over the ink", drawingPanels, panelBounds())
        compose.onNodeWithTag("recognized_result").assertExists()
        capture("04-recognized")
    }

    private fun panelBounds(): Map<String, Rect> =
        listOf("drawing_canvas", "game_header_panel", "game_tools_panel", "game_side_panel")
            .mapNotNull { tag ->
                compose.onAllNodesWithTag(tag).fetchSemanticsNodes().singleOrNull()?.let { tag to it.boundsInRoot }
            }
            .toMap()

    private fun click(tag: String, scroll: Boolean = false) {
        val node = compose.onNodeWithTag(tag)
        if (scroll) node.performScrollTo()
        node.performClick()
        compose.waitForIdle()
    }

    private fun text(resource: Int) {
        compose.onNodeWithText(compose.activity.getString(resource)).performScrollTo().performClick()
        compose.waitForIdle()
    }

    private fun directory(): File =
        File(InstrumentationRegistry.getInstrumentation().targetContext.filesDir, "store-screenshots").also {
            check(it.exists() || it.mkdirs())
        }

    private fun capture(name: String, isCurrent: () -> Boolean = { true }): Boolean {
        compose.waitForIdle()
        SystemClock.sleep(SETTLE_MS)
        if (!isCurrent()) return false
        val bitmap = checkNotNull(InstrumentationRegistry.getInstrumentation().uiAutomation.takeScreenshot())
        return try {
            if (isCurrent()) saveCapture(bitmap, name, isCurrent) else false
        } finally {
            bitmap.recycle()
        }
    }

    private fun saveCapture(bitmap: Bitmap, name: String, isCurrent: () -> Boolean): Boolean {
        val output = File(directory(), "$name.png")
        output.outputStream().use {
            check(bitmap.compress(Bitmap.CompressFormat.PNG, PNG_QUALITY, it))
        }
        return isCurrent().also { current ->
            if (!current) check(output.delete())
        }
    }

    private companion object {
        const val DRAWING_CAPTURE_MS = 650L
        const val MAX_CAPTURE_ATTEMPTS = 3
        const val LOAD_TIMEOUT_MS = 60_000L
        const val SETTLE_MS = 350L
        const val PNG_QUALITY = 100
    }
}
