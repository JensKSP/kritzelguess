/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess

import android.app.KeyguardManager
import android.graphics.Bitmap
import android.os.SystemClock
import android.view.WindowManager
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isEnabled
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.lifecycle.ViewModelProvider
import androidx.test.espresso.Espresso.closeSoftKeyboard
import androidx.test.platform.app.InstrumentationRegistry
import de.koehlerspeyer.games.kritzelguess.data.PlayerProfile
import de.koehlerspeyer.games.kritzelguess.data.PlayerRepository
import de.koehlerspeyer.games.kritzelguess.game.GamePhase
import de.koehlerspeyer.games.kritzelguess.game.GameViewModel
import de.koehlerspeyer.games.kritzelguess.game.MAX_PLAYERS
import de.koehlerspeyer.games.kritzelguess.game.PlayerSetup
import de.koehlerspeyer.games.kritzelguess.multiplayer.PlayerSymbol
import de.koehlerspeyer.games.kritzelguess.ui.QuickGame
import de.koehlerspeyer.games.kritzelguess.ui.symbolLabel
import java.io.File
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.RuleChain

/** Opt-in captures of the actual app, touchscreen ink and local ONNX recognition. */
class StoreScreenshotCaptureTest {
    private val compose = createAndroidComposeRule<MainActivity>()
    private var drawingCapture = JSONObject()
    private var drawingPanels = emptyMap<String, Rect>()
    @get:Rule
    val rules: RuleChain = RuleChain.outerRule(LocalE2eLocaleRule()).around(PlayTogetherAccessRule()).around(compose)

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
        val initial = ViewModelProvider(compose.activity)[GameViewModel::class.java]
        compose.waitUntil(LOAD_TIMEOUT_MS) {
            compose.onAllNodes(hasTestTag("profile_button") and isEnabled()).fetchSemanticsNodes().isNotEmpty()
        }
        val sketch = CaptureDrawing.read(initial.config.brushWidth)
        val activity = compose.activity
        val game = compose.runOnIdle { sketch?.createGame(activity, initial) ?: initial }
        compose.activity.useTestAgeChecker(game)
        compose.waitUntil(LOAD_TIMEOUT_MS) { !game.state.value.isLoading }
        assertFalse(game.state.value.isDemo)
        if (sketch != null) prepareProfile(sketch.scene) else nameDefaultProfile()
        capture("01-home")
        preparePlayers(sketch?.scene)
        val target = if (sketch == null) captureDrawingRound(game) else captureSketch(game, sketch)
        captureRecognition(game)
        sketch?.recorderCue("video-end")
        val result = game.state.value.roundResults.last()
        assertEquals(target, result.target)
        val metadata =
            JSONObject()
                .put("target", target)
                .put("language", compose.activity.resources.configuration.locales[0].language)
                .put("drawingSha256", sketch?.sha256)
                .put("scene", sketch?.run { scene.report() })
                .put("difficulty", result.model.name)
                .put("activeNames", JSONArray(game.state.value.players))
                .put("guesses", JSONArray(result.guessHistory.map { it.label }))
                .put("model", "ViTamin-S")
                .put("versionName", BuildConfig.VERSION_NAME)
                .put("versionCode", BuildConfig.VERSION_CODE)
                .put("points", result.points)
                .put("elapsedMs", result.elapsedMilliseconds)
                .put("package", instrumentation.targetContext.packageName)
                .put("drawingPlacement", drawingPlacement())
                .put("drawingCapture", drawingCapture)
        instrumentation.runOnMainSync { game.home() }
        captureOtherModes(sketch?.scene)
        File(directory(), "capture.json").writeText(metadata.toString(2) + "\n")
    }

    // The artist plays as Player 1, so their name and symbol are the profile, set on the profile page like a player
    // would.
    private fun prepareProfile(scene: CaptureScene) {
        PlayerRepository(compose.activity).save(PlayerSetup(count = MAX_PLAYERS, guests = scene.guests))
        compose.editProfile(name = scene.artist, symbol = scene.symbol)
    }

    // Without a scene, Player 1 keeps the screenshot language's default name, like a player who never changed it.
    private fun nameDefaultProfile() {
        val name = compose.activity.getString(R.string.player_number, 1)
        compose.runOnIdle { PlayerRepository(compose.activity).saveProfile(PlayerProfile(name, PlayerSymbol.HAT)) }
        compose.waitUntil(LOAD_TIMEOUT_MS) {
            compose
                .onAllNodes(hasTestTag("profile_button") and hasText(name, substring = true))
                .fetchSemanticsNodes()
                .isNotEmpty()
        }
    }

    private fun preparePlayers(scene: CaptureScene?) {
        compose.openQuickGame(QuickGame.TURNS)
        click("player_count_4")
        if (scene != null) {
            compose.onNodeWithTag("player_profile").assert(hasText(scene.artist, substring = true))
            scene.guests.forEachIndexed { index, name ->
                compose.onNodeWithTag("player_name_${index + 1}").assert(hasText(name))
            }
        }
        capture("02-pass-and-play")
        val count = scene?.playerCount ?: 1
        if (count > 1) {
            click("player_count_$count", scroll = true)
            closeSoftKeyboard()
            click("confirm_players")
        } else {
            closeSoftKeyboard()
            text(R.string.cancel_player_setup)
            compose.playAlone()
        }
    }

    private fun captureOtherModes(scene: CaptureScene?) {
        compose.openQuickGame(QuickGame.STREAK)
        capture("05-all-you-can-draw")
        text(R.string.cancel_player_setup)
        compose.tapPageBack()
        click("play_together", scroll = true)
        // The lobby opens under the profile set up before Home. The pill's text is its own node below the tagged
        // surface.
        val host = scene?.artist ?: compose.activity.getString(R.string.player_number, 1)
        val lobbyName = hasTestTag("multiplayer_lobby_name") and hasAnyDescendant(hasText(host, substring = true))
        compose.waitUntil(LOAD_TIMEOUT_MS) { compose.onAllNodes(lobbyName).fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag("multiplayer_profile").performScrollTo()
        // The profile's saved symbol must reach the lobby the screenshot shows.
        val symbol = compose.activity.getString(symbolLabel(scene?.symbol ?: PlayerSymbol.HAT))
        compose
            .onNode(hasText(symbol) and hasAnyAncestor(hasTestTag("multiplayer_profile")), useUnmergedTree = true)
            .assertExists()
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

    private fun captureSketch(game: GameViewModel, sketch: CaptureDrawing): String {
        compose.waitUntil(LOAD_TIMEOUT_MS) { game.state.value.isRoundStartEnabled }
        assertEquals(sketch.target, game.state.value.target)
        assertEquals(sketch.scene.activeNames, game.state.value.players)
        assertEquals(sketch.scene.roundSeconds * 1000L, game.state.value.roundDurationMs)
        if (game.state.value.isMultiplayer) {
            compose.onNodeWithTag("current_player").assert(hasText(sketch.scene.artist, substring = true))
        }
        compose.waitForIdle()
        sketch.recorderCue("video-start")
        click("start_round")
        compose.waitUntil(LOAD_TIMEOUT_MS) { game.state.value.isDrawingEnabled }
        compose.awaitDrawingPrompt()
        drawingPanels = panelBounds()
        val timeoutMs = sketch.scene.startTimeoutMs(game.state.value.elapsedMilliseconds)
        compose.waitUntil(timeoutMs) { game.state.value.elapsedMilliseconds >= sketch.scene.drawAtMs }
        var frames = 0
        var previousMs = 0L
        LocalReferenceTrace.draw(
            game = game,
            target = sketch.target,
            timedDrawing = sketch.drawing,
            onFrame = { progress ->
                // Compose test clocks otherwise stop rendering between the two screenshot assertions.
                compose.mainClock.advanceTimeBy(progress.elapsedMs - previousMs, ignoreFrameDuration = true)
                previousMs = progress.elapsedMs
                frames = progress.frameCount
            },
            onProgress = {},
        )
        val playback = drawingPlacement().getJSONObject("playback")
        val expected = sketch.drawing.strokes.size
        check(playback.getInt("completedStrokes") == expected && game.document.snapshot().strokes.size == expected) {
            "Incomplete ${sketch.target} before recognition: $playback"
        }
        compose.mainClock.advanceTimeByFrame()
        // Let Compose apply the last pen lift and wait for Android layout and drawing to settle.
        compose.waitForIdle()
        val progress =
            TraceProgress(strokeIndex = expected - 1, frameCount = frames, elapsedMs = playback.getLong("elapsedMs"))
        drawingCapture =
            checkNotNull(acquireDrawing(game, progress)) {
                "Drawing completed too close to recognition: ${sketch.target}"
            }
        return sketch.target
    }

    private fun captureDrawingRound(game: GameViewModel): String {
        repeat(MAX_CAPTURE_ATTEMPTS) { attempt ->
            if (attempt > 0) {
                InstrumentationRegistry.getInstrumentation().runOnMainSync {
                    game.home()
                    game.playAgain(listOf("Player 1"))
                }
                compose.waitForIdle()
            }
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
                            settle()
                            acquireDrawing(game, progress)?.let { evidence ->
                                drawingCapture = evidence
                                isCaptured = true
                            }
                        }
                    },
                    onProgress = {},
                )
            assertTrue(strokes > 0)
            // Random reference drawings can time out. Only keep a matched drawing/result pair.
            if (isCaptured && awaitResult(game) == GamePhase.Recognized) return target
        }
        error("No recognized drawing/result pair after $MAX_CAPTURE_ATTEMPTS random prompts")
    }

    private fun awaitResult(game: GameViewModel): GamePhase {
        compose.waitUntil(game.state.value.roundDurationMs + LOAD_TIMEOUT_MS) {
            game.state.value.isTerminal
        }
        return game.state.value.phase
    }

    private fun captureRecognition(game: GameViewModel) {
        assertEquals(GamePhase.Recognized, awaitResult(game))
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

    private fun settle() {
        compose.waitForIdle()
        SystemClock.sleep(SETTLE_MS)
    }

    private fun capture(name: String) {
        settle()
        acquire<Unit>(name) {}
    }

    private fun acquireDrawing(game: GameViewModel, progress: TraceProgress): JSONObject? {
        if (game.state.value.phase != GamePhase.Drawing) return null
        return acquire("03-drawing") {
            // Check the phase and copy the document metadata together, before slow PNG encoding.
            compose.runOnUiThread {
                if (game.state.value.phase == GamePhase.Drawing) progress.evidence(game.document) else null
            }
        }
    }

    private fun <T : Any> acquire(name: String, snapshot: () -> T?): T? {
        val bitmap = checkNotNull(InstrumentationRegistry.getInstrumentation().uiAutomation.takeScreenshot())
        return try {
            snapshot()?.also { saveCapture(bitmap, name) }
        } finally {
            bitmap.recycle()
        }
    }

    private fun saveCapture(bitmap: Bitmap, name: String) {
        val output = File(directory(), "$name.png")
        output.outputStream().use {
            check(bitmap.compress(Bitmap.CompressFormat.PNG, PNG_QUALITY, it))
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
