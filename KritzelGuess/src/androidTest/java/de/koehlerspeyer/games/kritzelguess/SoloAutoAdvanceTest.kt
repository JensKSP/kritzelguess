/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess

import android.app.KeyguardManager
import android.os.SystemClock
import android.view.WindowManager
import android.view.accessibility.AccessibilityNodeInfo
import androidx.core.content.edit
import androidx.lifecycle.ViewModelProvider
import androidx.test.ext.junit.rules.ActivityScenarioRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import de.koehlerspeyer.games.kritzelguess.game.GameFormat
import de.koehlerspeyer.games.kritzelguess.game.GameMode
import de.koehlerspeyer.games.kritzelguess.game.GamePhase
import de.koehlerspeyer.games.kritzelguess.game.GameViewModel
import de.koehlerspeyer.games.kritzelguess.game.MAX_ROUND_DURATION_MS
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.ExternalResource
import org.junit.rules.RuleChain
import org.junit.runner.RunWith

/** Actual Activity/ONNX/LaunchedEffect timers: no Compose test clock or replacement analysis engine. */
@RunWith(AndroidJUnit4::class)
@Suppress("TooManyFunctions") // One actual Activity fixture owns the wall-clock, recognition and accessibility journey.
class SoloAutoAdvanceTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context = instrumentation.targetContext
    private val preferences = context.getSharedPreferences("experience", 0)
    private var originalDelay: Int? = null
    private var hasOriginalDelay = false
    private val environment =
        object : ExternalResource() {
            override fun before() {
                assumeTrue(
                    "Auto-advance instrumentation requires isolated QA data",
                    context.packageName.endsWith(".qa"),
                )
                hasOriginalDelay = preferences.contains(DELAY_KEY)
                originalDelay = preferences.getInt(DELAY_KEY, 0)
                preferences.edit(commit = true) { remove(DELAY_KEY) }
            }

            override fun after() {
                preferences.edit(commit = true) {
                    if (hasOriginalDelay) putInt(DELAY_KEY, checkNotNull(originalDelay)) else remove(DELAY_KEY)
                }
            }
        }
    private val activity = ActivityScenarioRule(MainActivity::class.java)
    @get:Rule val rules: RuleChain = RuleChain.outerRule(environment).around(activity)
    private lateinit var game: GameViewModel

    @Before
    fun prepareRealGame() {
        activity.scenario.onActivity { current ->
            check(!current.getSystemService(KeyguardManager::class.java).isDeviceLocked)
            current.window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
        showGameWithQuickPrompts()
        await("real model initialization") { !game.state.value.isLoading }
        assertFalse(game.state.value.isDemo)
        instrumentation.runOnMainSync {
            game.setFormat(GameFormat.POINTS_CHALLENGE)
            game.setGameMode(GameMode.EASY)
            game.setRoundDuration(ROUND_MS)
        }
        await("Easy model ready") { !game.state.value.isLoading }
    }

    @After
    fun leaveGame() {
        if (::game.isInitialized) instrumentation.runOnMainSync { game.home() }
    }

    @Test
    fun threeSecondsUsesRealClock() {
        // With no saved choice, the very first recognition should start the three-second countdown.
        assertFalse(preferences.contains(DELAY_KEY))
        startGame()
        val recognizedAt = recognizeCurrentObject()
        awaitCountdown(THREE_SECONDS)
        assertAutomaticAdvance(recognizedAtMs = recognizedAt, seconds = THREE_SECONDS, nextRound = 2)
    }

    @Test
    fun savedOffStaysManual() {
        configureDelay(0)
        activity.scenario.recreate()
        showGameWithQuickPrompts()
        startGame()
        val recognizedAt = recognizeCurrentObject()
        waitPastDelay(recognizedAt, THREE_SECONDS)
        assertEquals(GamePhase.Recognized, game.state.value.phase)
        assertEquals(1, game.state.value.currentRound)
        awaitLabel(context.getString(R.string.next_round))
    }

    @Test
    fun fiveSecondsCancelAndRecreate() {
        configureDelay(FIVE_SECONDS)
        activity.scenario.recreate()
        showGameWithQuickPrompts()
        assertEquals(FIVE_SECONDS, preferences.getInt(DELAY_KEY, 0))
        startGame()
        val firstRecognition = recognizeCurrentObject()
        awaitCountdown(FIVE_SECONDS)
        clickLabel(context.getString(R.string.cancel_auto_advance))
        waitPastDelay(firstRecognition, FIVE_SECONDS)
        assertEquals(GamePhase.Recognized, game.state.value.phase)
        assertEquals(1, game.state.value.currentRound)
        clickLabel(context.getString(R.string.next_round))
        await("second drawing round") { game.state.value.phase == GamePhase.Drawing }
        val secondRecognition = recognizeCurrentObject()
        awaitCountdown(FIVE_SECONDS)
        assertAutomaticAdvance(recognizedAtMs = secondRecognition, seconds = FIVE_SECONDS, nextRound = 3)
    }

    // Shows the real app, model and clock with only [PROMPTS] to draw. The model names one label per try, three seconds
    // apart, so a random prompt can outlast the round: on a fast emulator with the CI phone screen, 8 of the 150 Easy
    // references need more than 30 s and window, bottle and combination_lock are not named within 120 s; envelope,
    // which timed out on CI, needs 25 s. The Activity's ViewModel store keeps this game through recreation.
    private fun showGameWithQuickPrompts() {
        lateinit var shown: MainActivity
        activity.scenario.onActivity { current ->
            shown = current
            val stock = ViewModelProvider(current)[GameViewModel::class.java]
            // Stop the stock game's model, so only this game runs inference.
            stock.home()
            val config = stock.config.copy(targetAllowlist = PROMPTS)
            val factory = AppContainer(current.applicationContext, config).viewModelFactory
            game = ViewModelProvider(current, factory)[QUICK_PROMPT_GAME, GameViewModel::class.java]
        }
        shown.useTestAgeChecker(game)
    }

    private fun configureDelay(seconds: Int) {
        clickLabel(context.getString(R.string.options))
        clickLabel(
            if (seconds == 0) context.getString(R.string.off) else context.getString(R.string.seconds_short, seconds),
        )
        assertEquals(seconds, preferences.getInt(DELAY_KEY, -1))
        clickLabel(context.getString(R.string.back))
    }

    private fun startGame() {
        instrumentation.runOnMainSync { game.playAgain(listOf("Auto advance")) }
        await("start enabled") { game.state.value.isRoundStartEnabled }
        clickLabel(context.getString(R.string.start_round))
        await("drawing") { game.state.value.isDrawingEnabled }
    }

    private fun recognizeCurrentObject(): Long {
        val target = game.state.value.target
        assertTrue(LocalReferenceTrace.draw(game, target) {} > 0)
        // Any result ends the wait: a timed-out round can never turn into a recognition.
        await("real ONNX result for $target", game.state.value.roundDurationMs + LOAD_MS) {
            game.state.value.isTerminal
        }
        val result = game.state.value.roundResults.last()
        assertEquals(
            "Guesses for $target: ${result.guessHistory.map { "${it.label}@${it.elapsedMilliseconds}" }}",
            GamePhase.Recognized,
            game.state.value.phase,
        )
        assertFalse(game.state.value.isDemo)
        assertEquals(target, result.target)
        assertTrue(game.state.value.guessHistory.isNotEmpty())
        return SystemClock.elapsedRealtime()
    }

    private fun assertAutomaticAdvance(recognizedAtMs: Long, seconds: Int, nextRound: Int) {
        val earlyCheckAt = recognizedAtMs + seconds * SECOND_MS - EARLY_CHECK_MARGIN_MS
        SystemClock.sleep((earlyCheckAt - SystemClock.elapsedRealtime()).coerceAtLeast(0))
        assertEquals(nextRound - 1, game.state.value.currentRound)
        assertEquals(GamePhase.Recognized, game.state.value.phase)
        await("automatic round $nextRound", seconds * SECOND_MS + LOAD_MS) {
            game.state.value.currentRound == nextRound && game.state.value.phase == GamePhase.Drawing
        }
        assertTrue(SystemClock.elapsedRealtime() - recognizedAtMs >= seconds * SECOND_MS - TIMER_TOLERANCE_MS)
        assertEquals(nextRound - 1, game.state.value.roundResults.size)
    }

    private fun waitPastDelay(recognizedAtMs: Long, seconds: Int) {
        val completedAt = recognizedAtMs + seconds * SECOND_MS + CANCELED_MARGIN_MS
        SystemClock.sleep((completedAt - SystemClock.elapsedRealtime()).coerceAtLeast(0))
    }

    private fun clickLabel(label: String) {
        awaitLabel(label)
        var node = checkNotNull(findLabel(label))
        while (!node.isClickable && node.parent != null) node = checkNotNull(node.parent)
        check(node.isEnabled && node.performAction(AccessibilityNodeInfo.ACTION_CLICK)) { "Cannot click $label" }
        instrumentation.waitForIdleSync()
    }

    private fun awaitLabel(label: String) = await("rendered $label") { findLabel(label) != null }

    // Each number shows for one second, but reading the screen once took 2.7 s on a loaded emulator. So any number of
    // the countdown will do here; assertAutomaticAdvance checks its full length against the clock.
    private fun awaitCountdown(seconds: Int) {
        val labels = (1..seconds).map { context.getString(R.string.auto_advance_countdown, it) }.toSet()
        await("rendered countdown from $seconds s") { findLabel(labels) != null }
    }

    private fun findLabel(label: String): AccessibilityNodeInfo? = findLabel(setOf(label))

    private fun findLabel(labels: Set<String>): AccessibilityNodeInfo? {
        val root = instrumentation.uiAutomation.rootInActiveWindow
        return if (root?.packageName?.toString() == context.packageName) findNode(root, labels) else null
    }

    private fun findNode(node: AccessibilityNodeInfo, labels: Set<String>): AccessibilityNodeInfo? {
        val hasMatchingLabel = node.text?.toString() in labels || node.contentDescription?.toString() in labels
        return if (node.isVisibleToUser && hasMatchingLabel) {
            node
        } else {
            (0 until node.childCount).firstNotNullOfOrNull { index ->
                node.getChild(index)?.let { findNode(it, labels) }
            }
        }
    }

    private fun await(description: String, timeoutMs: Long = LOAD_MS, condition: () -> Boolean) {
        val deadline = SystemClock.elapsedRealtime() + timeoutMs
        while (!condition()) {
            check(SystemClock.elapsedRealtime() < deadline) { "Timed out waiting for $description" }
            assertNull(game.state.value.error)
            SystemClock.sleep(POLL_MS)
        }
    }

    private companion object {
        const val DELAY_KEY = "auto_advance_seconds"
        const val THREE_SECONDS = 3
        const val FIVE_SECONDS = 5
        const val SECOND_MS = 1_000L
        // A loaded runner draws and infers several times slower: Nightly 18 did not recognize plate, which a fast
        // emulator names after 6 s, within a 30 s round. The countdown under test starts at recognition, so the longest
        // round only lengthens a failing run.
        const val ROUND_MS = MAX_ROUND_DURATION_MS
        const val QUICK_PROMPT_GAME = "quick-prompts"
        // Single-stroke references the model names on its second try, about 6 s into the round on a fast emulator.
        val PROMPTS = setOf("cat", "apple", "heart")
        const val LOAD_MS = 15_000L
        const val POLL_MS = 25L
        const val EARLY_CHECK_MARGIN_MS = 750L
        const val TIMER_TOLERANCE_MS = 250L
        const val CANCELED_MARGIN_MS = 500L
    }
}
