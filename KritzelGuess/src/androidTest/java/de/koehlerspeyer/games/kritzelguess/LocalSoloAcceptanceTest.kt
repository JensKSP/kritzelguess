/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess

import android.app.KeyguardManager
import android.os.SystemClock
import android.view.WindowManager
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isEnabled
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextReplacement
import androidx.lifecycle.ViewModelProvider
import androidx.test.platform.app.InstrumentationRegistry
import de.koehlerspeyer.games.kritzelguess.data.HighScoreEntry
import de.koehlerspeyer.games.kritzelguess.data.HighScoreRepository
import de.koehlerspeyer.games.kritzelguess.data.HighScoreTable
import de.koehlerspeyer.games.kritzelguess.game.GamePhase
import de.koehlerspeyer.games.kritzelguess.game.GameViewModel
import de.koehlerspeyer.games.kritzelguess.game.RoundOutcome
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.RuleChain

/** Dedicated QA matrix runner. The app's production model, clock, prompt and UI remain in control. */
@Suppress("TooManyFunctions") // One full UI journey owns the Activity, real inference and evidence lifecycle.
class LocalSoloAcceptanceTest {
    private val compose = createAndroidComposeRule<MainActivity>()
    @get:Rule val rules: RuleChain = RuleChain.outerRule(LocalE2eLocaleRule()).around(compose)
    private lateinit var config: LocalSoloConfig
    private lateinit var journal: LocalSoloJournal
    private var scoresBefore = emptyList<HighScoreEntry>()

    @Test
    @Suppress("TooGenericExceptionCaught") // Preserve device evidence before rethrowing the original failure.
    fun completeRealSoloGame() {
        val args = InstrumentationRegistry.getArguments()
        assumeTrue("Dedicated QA solo runner required", args.getString("solo") == "1")
        config = LocalSoloConfig(args)
        journal = LocalSoloJournal(config, ::model)
        try {
            prepareHome()
            configureOptions()
            startGame()
            exerciseInkControls()
            recognizeObject("first")
            if (config.isSurvival) {
                advanceRound()
                recognizeObject("second")
                advanceRound()
            } else {
                advanceRound()
                text(R.string.skip)
                await("skip result") { model().state.value.phase == GamePhase.Skipped }
                val skipped = model().state.value.roundResults.last()
                assertEquals(RoundOutcome.SKIPPED, skipped.outcome)
                journal.publish("skipped")
                advanceRound()
            }
            timeoutRound()
            checkSummaryAndReplay()
            journal.publish("done")
        } catch (failure: Throwable) {
            journal.publish("failed", JSONObject().put("error", failure.stackTraceToString()))
            journal.screenshot("failure")
            throw failure
        }
    }

    private fun model(): GameViewModel = ViewModelProvider(compose.activity)[GameViewModel::class.java]

    private fun prepareHome() {
        check(!compose.activity.getSystemService(KeyguardManager::class.java).isDeviceLocked) {
            "Unlock the physical device before solo acceptance"
        }
        InstrumentationRegistry.getInstrumentation().runOnMainSync {
            compose.activity.window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
        await("model ready") { !model().state.value.isLoading }
        assertFalse(model().state.value.isDemo)
        assertNull(model().state.value.error)
        journal.screenshot("home")
        text(if (config.isSurvival) R.string.all_you_can_draw else R.string.points_challenge, scroll = true)
        text(R.string.how_to_play, scroll = true)
        journal.screenshot("help")
        text(R.string.back)
        journal.publish("home_help")
    }

    private fun configureOptions() {
        text(R.string.options, scroll = true)
        val modeTag = "mode_${config.mode.name.lowercase()}"
        awaitEnabled(modeTag)
        click(modeTag, scroll = true)
        await("selected model ready") {
            !model().state.value.isLoading && model().state.value.gameMode == config.mode
        }
        if (config.isSurvival) {
            compose.onNodeWithTag("mode_random").assertDoesNotExist()
            compose.onNodeWithTag("mode_increasing").assertDoesNotExist()
        }
        duration(MAX_DURATION_SECONDS)
        assertEquals(MAX_DURATION_MS, model().state.value.roundDurationMs)
        journal.screenshot("settings_120s")
        duration(MIN_DURATION_SECONDS)
        assertEquals(MIN_DURATION_MS, model().state.value.roundDurationMs)
        click("auto_advance_0", scroll = true)
        journal.screenshot("settings_30s")
        val close = compose.onAllNodesWithTag("close_options").fetchSemanticsNodes()
        if (close.isNotEmpty()) click("close_options") else text(R.string.options, scroll = true)
        journal.publish("options_boundaries")
    }

    private fun duration(seconds: Float) {
        compose.onNodeWithTag("round_duration").performScrollTo().performSemanticsAction(SemanticsActions.SetProgress) {
            it(seconds)
        }
        compose.waitForIdle()
    }

    private fun startGame() {
        // The solo player is Player 1, named by the profile on Home.
        click("profile_button", scroll = true)
        compose.onNodeWithTag("profile_name").performTextReplacement(config.playerName)
        click("profile_save")
        awaitEnabled("play")
        click("play", scroll = true)
        // All you can draw is solo and starts at once; Points challenge asks who else plays.
        if (!config.isSurvival) {
            await("player setup dialog") {
                compose.onAllNodesWithTag("confirm_players").fetchSemanticsNodes().isNotEmpty()
            }
            click("player_count_1", scroll = true)
            click("confirm_players")
        }
        await("ready to start") { model().state.value.isRoundStartEnabled }
        assertEquals(1, model().state.value.players.size)
        scoresBefore = scoreRepository().load()
        journal.screenshot("start")
        click("start_round")
        await("drawing") { model().state.value.isDrawingEnabled }
        journal.screenshot("drawing_empty")
        journal.publish("started")
    }

    private fun exerciseInkControls() {
        drawTinyStroke()
        assertFalse(model().document.isEmpty)
        text(R.string.undo)
        assertTrue(model().document.isEmpty)
        drawTinyStroke()
        text(R.string.clear)
        assertTrue(model().document.isEmpty)
        journal.publish("undo_clear")
    }

    private fun drawTinyStroke() {
        compose.awaitDrawingPrompt()
        val area = DrawingTraceArea.read(model())
        val center = area.safe.center - area.canvas.topLeft
        val x = area.viewport.toLogicalX(center.x)
        val y = area.viewport.toLogicalY(center.y)
        InstrumentationRegistry.getInstrumentation().runOnMainSync {
            model().begin(x = x, y = y)
            model().point(x = x + 10f, y = y + 10f)
            model().finish()
        }
    }

    private fun recognizeObject(name: String) {
        compose.awaitDrawingPrompt()
        val target = model().state.value.target
        val strokes = LocalReferenceTrace.draw(model(), target) {}
        assertTrue(strokes > 0)
        journal.publish("${name}_traced", JSONObject().put("strokes", strokes))
        journal.screenshot("${name}_drawing")
        await("real recognition of $target", model().state.value.roundDurationMs + LOAD_TIMEOUT_MS) {
            model().state.value.phase == GamePhase.Recognized
        }
        assertFalse(model().state.value.isDemo)
        val result = model().state.value.roundResults.last()
        assertEquals(target, result.target)
        assertEquals(RoundOutcome.RECOGNIZED, result.outcome)
        assertTrue(result.guessHistory.isNotEmpty())
        click("result_history", scroll = true)
        compose.onNodeWithText(compose.activity.getString(R.string.close_history)).assertExists()
        journal.screenshot("${name}_history")
        text(R.string.close_history)
        checkResultInputLocked()
        journal.screenshot("${name}_result")
        journal.publish("${name}_recognized")
    }

    private fun checkResultInputLocked() {
        val before = model().document.revision
        InstrumentationRegistry.getInstrumentation().runOnMainSync {
            model().begin(x = 20f, y = 20f)
            model().point(x = 25f, y = 25f)
            model().clear()
            model().undo()
        }
        assertEquals(before, model().document.revision)
    }

    private fun advanceRound() {
        click("next_round_button", scroll = true)
        await("next drawing round") { model().state.value.isDrawingEnabled }
        assertTrue(model().document.isEmpty)
        assertTrue(model().state.value.guessHistory.isEmpty())
        journal.publish("round_${model().state.value.currentRound}_started")
    }

    private fun timeoutRound() {
        val limit = model().state.value.roundDurationMs
        assertTrue(limit in MIN_DURATION_MS..MAX_DURATION_MS)
        val beganAt = SystemClock.elapsedRealtime()
        await("real wall-clock timeout", limit + LOAD_TIMEOUT_MS) {
            model().state.value.phase == GamePhase.TurnFailed
        }
        val result = model().state.value.roundResults.last()
        assertEquals(RoundOutcome.TIMED_OUT, result.outcome)
        assertEquals(0, result.points)
        assertTrue(result.elapsedMilliseconds >= limit)
        journal.screenshot("timeout_result")
        journal.publish("timed_out", JSONObject().put("observedWaitMs", SystemClock.elapsedRealtime() - beganAt))
    }

    private fun checkSummaryAndReplay() {
        click("next_round_button", scroll = true)
        await("complete summary") { model().state.value.phase == GamePhase.GameComplete }
        compose.onNodeWithText(compose.activity.getString(R.string.summary_title)).assertExists()
        val results = model().state.value.roundResults
        assertEquals(3, results.size)
        val recognized = if (config.isSurvival) 2 else 1
        assertEquals(recognized, results.count { it.outcome == RoundOutcome.RECOGNIZED })
        journal.screenshot("summary")
        journal.publish("summary")
        checkHighScore()
        text(R.string.play_again, scroll = true)
        if (!config.isSurvival) click("confirm_players")
        await("play again ready") { model().state.value.isRoundStartEnabled }
        assertTrue(model().state.value.roundResults.isEmpty())
        assertEquals(1, model().state.value.currentRound)
        journal.screenshot("play_again")
        journal.publish("play_again")
        InstrumentationRegistry.getInstrumentation().runOnMainSync { model().home() }
        text(R.string.high_scores, scroll = true)
        journal.screenshot("high_scores")
        text(R.string.close)
    }

    private fun checkHighScore() {
        val state = model().state.value
        val repository = scoreRepository()
        val expected =
            HighScoreTable.insert(
                entries = scoresBefore,
                name = config.playerName,
                score = state.totalScore,
                details = HighScoreTable.details(state.roundResults),
            )
        val isQualified = HighScoreTable.qualifies(scoresBefore, state.totalScore)
        await("leaderboard qualification") { repository.load() == expected }
        assertEquals(isQualified, repository.load().any { it.name == config.playerName })
        journal.publish("high_score_evaluated", JSONObject().put("isQualified", isQualified))
    }

    private fun scoreRepository(): HighScoreRepository {
        val difficulty = model().state.value.selectedModel
        return if (config.isSurvival) {
            HighScoreRepository(compose.activity, difficulty)
        } else {
            HighScoreRepository(compose.activity)
        }
    }

    private fun awaitEnabled(tag: String) {
        await("visible enabled $tag") {
            compose.onAllNodes(hasTestTag(tag) and isEnabled()).fetchSemanticsNodes().isNotEmpty()
        }
    }

    private fun click(tag: String, scroll: Boolean = false) {
        val node = compose.onNodeWithTag(tag)
        if (scroll) node.performScrollTo()
        node.performClick()
        compose.waitForIdle()
    }

    private fun text(resource: Int, scroll: Boolean = false) {
        val label = compose.activity.getString(resource)
        val node = compose.onNode(hasText(label) or hasContentDescription(label))
        if (scroll) node.performScrollTo()
        node.performClick()
        compose.waitForIdle()
    }

    private fun await(description: String, timeoutMs: Long = LOAD_TIMEOUT_MS, condition: () -> Boolean) {
        val deadline = SystemClock.elapsedRealtime() + timeoutMs
        while (!condition()) {
            check(SystemClock.elapsedRealtime() < deadline) { "Timed out waiting for $description" }
            assertNull(model().state.value.error)
            SystemClock.sleep(POLL_MS)
        }
        compose.waitForIdle()
    }

    private companion object {
        const val LOAD_TIMEOUT_MS = 15_000L
        const val POLL_MS = 100L
        const val MIN_DURATION_SECONDS = 30f
        const val MAX_DURATION_SECONDS = 120f
        const val MIN_DURATION_MS = 30_000L
        const val MAX_DURATION_MS = 120_000L
    }
}
