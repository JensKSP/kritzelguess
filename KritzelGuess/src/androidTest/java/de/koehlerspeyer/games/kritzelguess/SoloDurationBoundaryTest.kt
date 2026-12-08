/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess

import android.app.KeyguardManager
import android.os.SystemClock
import android.util.Log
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
import de.koehlerspeyer.games.kritzelguess.game.RoundOutcome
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

/** Maximum timer boundary using the stock Activity/model and actual elapsed realtime. */
@RunWith(AndroidJUnit4::class)
class SoloDurationBoundaryTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context = instrumentation.targetContext
    private val audio = context.getSharedPreferences("audio", 0)
    private val experience = context.getSharedPreferences("experience", 0)
    private var isOriginalMusicEnabled = true
    private var hasOriginalMusic = false
    private var originalAdvance = 0
    private var hasOriginalAdvance = false
    private var isScreenInitiallyKeptOn = false
    private val environment =
        object : ExternalResource() {
            override fun before() {
                assumeTrue("Duration instrumentation requires isolated QA data", context.packageName.endsWith(".qa"))
                hasOriginalMusic = audio.contains(MUSIC_KEY)
                isOriginalMusicEnabled = audio.getBoolean(MUSIC_KEY, true)
                hasOriginalAdvance = experience.contains(ADVANCE_KEY)
                originalAdvance = experience.getInt(ADVANCE_KEY, 0)
                audio.edit(commit = true) { putBoolean(MUSIC_KEY, false) }
                experience.edit(commit = true) { putInt(ADVANCE_KEY, 0) }
            }

            override fun after() {
                audio.edit(commit = true) {
                    if (hasOriginalMusic) putBoolean(MUSIC_KEY, isOriginalMusicEnabled) else remove(MUSIC_KEY)
                }
                experience.edit(commit = true) {
                    if (hasOriginalAdvance) putInt(ADVANCE_KEY, originalAdvance) else remove(ADVANCE_KEY)
                }
            }
        }
    private val activity = ActivityScenarioRule(MainActivity::class.java)
    @get:Rule val rules: RuleChain = RuleChain.outerRule(environment).around(activity)
    private lateinit var game: GameViewModel
    private var roundStartedAtMs: Long? = null
    private var lastInputVersion = -1L

    @Before
    fun prepareMaximumRound() {
        activity.scenario.onActivity { current ->
            check(!current.getSystemService(KeyguardManager::class.java).isDeviceLocked)
            isScreenInitiallyKeptOn =
                current.window.attributes.flags and WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON != 0
            current.window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            game = ViewModelProvider(current)[GameViewModel::class.java]
        }
        await("stock real model ready") { !game.state.value.isLoading }
        assertFalse(game.state.value.isDemo)
        instrumentation.runOnMainSync {
            game.setFormat(GameFormat.POINTS_CHALLENGE)
            game.setGameMode(GameMode.EASY)
            game.setRoundDuration(MAX_DURATION_MS)
            game.playAgain(listOf("Duration bound"))
        }
        await("single-player start enabled") { game.state.value.isRoundStartEnabled }
        assertEquals(1, game.state.value.players.size)
        assertEquals(MAX_DURATION_MS, game.state.value.roundDurationMs)
    }

    @After
    fun restoreWindowAndGame() {
        if (::game.isInitialized) instrumentation.runOnMainSync { game.home() }
        activity.scenario.onActivity { current ->
            if (!isScreenInitiallyKeptOn) current.window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }

    @Test
    fun maximumRoundTimesOutOnce() {
        assertBlank(captureInk("before_start"))
        clickStart()
        await("actual drawing clock") { game.state.value.phase == GamePhase.Drawing }
        val startedAt = checkNotNull(game.state.value.startedAtMillis)
        roundStartedAtMs = startedAt
        assertBlank(captureInk("after_start"))
        Log.i(LOG_TAG, "Maximum round started; limitMs=$MAX_DURATION_MS")
        waitUntilWallTime(startedAt + BEYOND_MINIMUM_MS)
        assertEquals(GamePhase.Drawing, game.state.value.phase)
        assertTrue(game.state.value.elapsedMilliseconds >= MIN_DURATION_MS)
        assertTrue(game.state.value.roundTimeLeftMs > 0)
        assertTrue(game.state.value.roundResults.isEmpty())
        assertBlank(captureInk("at_35_seconds"))
        Log.i(LOG_TAG, "Still drawing beyond the 30-second minimum; activeMs=${game.state.value.elapsedMilliseconds}")
        val remainingWait = startedAt + MAX_DURATION_MS + READY_MS - SystemClock.elapsedRealtime()
        await("120-second timeout", remainingWait) { game.state.value.phase == GamePhase.TurnFailed }
        val elapsedWall = SystemClock.elapsedRealtime() - startedAt
        val result = game.state.value.roundResults.single()
        assertTrue(elapsedWall >= MAX_DURATION_MS)
        assertEquals(MAX_DURATION_MS, result.timeLimitMs)
        assertEquals(RoundOutcome.TIMED_OUT, result.outcome)
        assertTrue(result.elapsedMilliseconds in MAX_DURATION_MS..MAX_DURATION_MS + TIMER_MARGIN_MS)
        assertEquals(0, result.points)
        assertEquals(0L, game.state.value.roundTimeLeftMs)
        assertTrue(game.state.value.isTimedOut)
        assertEquals(0, game.state.value.guessAttempts)
        Log.i(LOG_TAG, "Timed out once; activeMs=${result.elapsedMilliseconds}; observedWallMs=$elapsedWall")
        waitUntilWallTime(SystemClock.elapsedRealtime() + STABILITY_MS)
        assertEquals(listOf(result), game.state.value.roundResults)
        assertEquals(1, game.state.value.currentRound)
    }

    private fun assertBlank(ink: DurationInk) {
        assertTrue("Expected untouched blank canvas: $ink", ink.strokeCount == 0 && ink.pointCount == 0)
        assertFalse("Unexpected active pointer stroke: $ink", ink.hasActiveStroke)
        assertEquals("Unexpected guesses on blank canvas: $ink", 0, ink.guessAttempts)
    }

    private fun captureInk(stage: String): DurationInk {
        var captured: DurationInk? = null
        instrumentation.runOnMainSync {
            val document = game.document
            val snapshot = document.snapshot()
            val state = game.state.value
            val firstStroke = snapshot.strokes.firstOrNull()
            val firstPoint = firstStroke?.run { points.firstOrNull() }
            val firstPointAt = firstPoint?.timestampMs
            val roundStart = roundStartedAtMs
            val firstPointOffset =
                if (firstPointAt != null && roundStart != null) {
                    firstPointAt - roundStart
                } else {
                    null
                }
            val ink =
                DurationInk(
                    strokeCount = snapshot.strokes.size,
                    pointCount = snapshot.strokes.sumOf { it.points.size },
                    hasActiveStroke = document.hasActiveStroke,
                    guessAttempts = state.guessAttempts,
                    firstPointAfterStartMs = firstPointOffset,
                )
            lastInputVersion = document.version.value
            captured = ink
            Log.i(
                LOG_TAG,
                "$stage: $ink; version=$lastInputVersion; revision=${snapshot.revision}; " +
                    "phase=${state.phase}; activeMs=${state.elapsedMilliseconds}; error=${state.error ?: "none"}",
            )
        }
        return checkNotNull(captured)
    }

    private fun clickStart() {
        val label = context.getString(R.string.start_round)
        await("rendered Start") { findLabel(label) != null }
        var node = checkNotNull(findLabel(label))
        while (!node.isClickable && node.parent != null) node = checkNotNull(node.parent)
        check(node.isEnabled && node.performAction(AccessibilityNodeInfo.ACTION_CLICK))
        instrumentation.waitForIdleSync()
    }

    private fun findLabel(label: String): AccessibilityNodeInfo? {
        val root = instrumentation.uiAutomation.rootInActiveWindow
        return if (root?.packageName?.toString() == context.packageName) findNode(root, label) else null
    }

    private fun findNode(node: AccessibilityNodeInfo, label: String): AccessibilityNodeInfo? {
        val hasMatchingLabel = node.text?.toString() == label || node.contentDescription?.toString() == label
        return if (node.isVisibleToUser && hasMatchingLabel) {
            node
        } else {
            val children = 0 until node.childCount
            children.firstNotNullOfOrNull { index -> node.getChild(index)?.let { findNode(it, label) } }
        }
    }

    private fun waitUntilWallTime(deadlineMs: Long) {
        while (SystemClock.elapsedRealtime() < deadlineMs) {
            assertNull(game.state.value.error)
            if (game.document.version.value != lastInputVersion) assertBlank(captureInk("ink_changed"))
            SystemClock.sleep(minOf(a = POLL_MS, b = deadlineMs - SystemClock.elapsedRealtime()).coerceAtLeast(0))
        }
    }

    private fun await(label: String, timeoutMs: Long = READY_MS, condition: () -> Boolean) {
        val deadline = SystemClock.elapsedRealtime() + timeoutMs
        while (!condition()) {
            check(SystemClock.elapsedRealtime() < deadline) { "Timed out waiting for $label" }
            assertNull(game.state.value.error)
            SystemClock.sleep(POLL_MS)
        }
    }

    private companion object {
        const val MUSIC_KEY = "music_enabled"
        const val ADVANCE_KEY = "auto_advance_seconds"
        const val LOG_TAG = "KGDurationBoundary"
        const val MAX_DURATION_MS = 120_000L
        const val MIN_DURATION_MS = 30_000L
        const val BEYOND_MINIMUM_MS = 35_000L
        const val READY_MS = 15_000L
        const val TIMER_MARGIN_MS = 2_000L
        const val STABILITY_MS = 1_500L
        const val POLL_MS = 100L
    }
}

private data class DurationInk(
    val strokeCount: Int,
    val pointCount: Int,
    val hasActiveStroke: Boolean,
    val guessAttempts: Int,
    val firstPointAfterStartMs: Long?,
)
