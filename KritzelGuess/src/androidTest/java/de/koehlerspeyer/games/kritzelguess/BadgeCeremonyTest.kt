/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess

import android.app.Dialog
import android.media.MediaPlayer
import android.os.SystemClock
import android.view.View
import android.view.ViewGroup
import android.view.inspector.WindowInspector
import android.widget.TextView
import androidx.compose.ui.platform.ViewRootForTest
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getAllSemanticsNodes
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.lifecycle.ViewModelProvider
import de.koehlerspeyer.games.kritzelguess.data.PlayerStatsRepository
import de.koehlerspeyer.games.kritzelguess.game.AppRoute
import de.koehlerspeyer.games.kritzelguess.game.Badge
import de.koehlerspeyer.games.kritzelguess.game.GameFormat
import de.koehlerspeyer.games.kritzelguess.game.GameMode
import de.koehlerspeyer.games.kritzelguess.game.GamePhase
import de.koehlerspeyer.games.kritzelguess.game.GameViewModel
import de.koehlerspeyer.games.kritzelguess.game.PlayMode
import de.koehlerspeyer.games.kritzelguess.game.PlayedGame
import de.koehlerspeyer.games.kritzelguess.game.PlayedRound
import de.koehlerspeyer.games.kritzelguess.game.PlayerStats
import de.koehlerspeyer.games.kritzelguess.game.StatsOutcome
import de.koehlerspeyer.games.kritzelguess.game.record
import de.koehlerspeyer.games.kritzelguess.ml.DrawingDifficulty
import de.koehlerspeyer.games.kritzelguess.ui.BadgeCeremonies
import de.koehlerspeyer.games.kritzelguess.ui.title
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.RuleChain

/**
 * The badge ceremony on the real app: after a local game it waits on the final results until the result cue has ended,
 * and Home replays one that was missed. Both mark the shown levels as seen.
 */
class BadgeCeremonyTest {
    private val compose = createAndroidComposeRule<MainActivity>()

    @get:Rule val rules: RuleChain = RuleChain.outerRule(EmptyJourney()).around(compose)

    private lateinit var previous: PlayerStats

    // An earlier game earned First Doodle and Lightning bronze, which no ceremony has shown yet.
    private val unseen =
        PlayerStats()
            .record(
                PlayedGame(
                    key = "badge-ceremony-test",
                    mode = PlayMode.SOLO,
                    format = GameFormat.POINTS_CHALLENGE,
                    gameMode = GameMode.EASY,
                    rounds =
                        listOf(
                            PlayedRound(
                                targetId = "apple",
                                difficulty = DrawingDifficulty.EASY,
                                outcome = StatsOutcome.RECOGNIZED,
                                elapsedMs = 4_000,
                                timeLimitMs = DrawingDifficulty.EASY.defaultRoundDurationMs,
                            ),
                        ),
                    isFinished = false,
                    score = 900,
                ),
            )

    private fun repository() = PlayerStatsRepository(compose.activity)

    private fun viewModel() = ViewModelProvider(compose.activity)[GameViewModel::class.java]

    private fun exists(tag: String) =
        compose.onAllNodesWithTag(tag, useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()

    @Before
    fun rememberStatistics() {
        previous = repository().load()
        compose.waitUntil(LOAD_TIMEOUT_MS) { !viewModel().state.value.isLoading }
    }

    @After
    fun restoreStatistics() {
        compose.runOnIdle {
            BadgeCeremonies.isEnabled = false
            viewModel().home()
            repository().save(previous)
        }
    }

    @Test
    fun cuesOpenWithTheirLengths() {
        mapOf(R.raw.badge_ceremony to 11_784, R.raw.badge_hit to 2_784).forEach { (resource, lengthMs) ->
            val player = checkNotNull(MediaPlayer.create(compose.activity, resource))
            try {
                assertEquals(lengthMs.toFloat(), player.duration.toFloat(), LENGTH_TOLERANCE_MS)
            } finally {
                player.release()
            }
        }
    }

    @Test
    fun ceremonyFollowsLocalGame() {
        compose.runOnIdle {
            viewModel().setFormat(GameFormat.POINTS_CHALLENGE)
            viewModel().setGameMode(GameMode.EASY)
        }
        compose.waitUntil(LOAD_TIMEOUT_MS) { !viewModel().state.value.isLoading }
        compose.runOnIdle { viewModel().playAgain(listOf("Ceremony")) }
        compose.waitUntil(LOAD_TIMEOUT_MS) { viewModel().state.value.isRoundStartEnabled }
        assertFalse(viewModel().state.value.isDemo)
        compose.runOnIdle {
            repository().save(unseen)
            BadgeCeremonies.isEnabled = true
            viewModel().startRound()
        }
        var lastResultAt = 0L
        repeat(viewModel().state.value.totalRounds) {
            compose.waitUntil(LOAD_TIMEOUT_MS) { viewModel().state.value.isDrawingEnabled }
            compose.runOnIdle { viewModel().skip() }
            compose.waitUntil(LOAD_TIMEOUT_MS) { viewModel().state.value.isTerminal }
            lastResultAt = SystemClock.elapsedRealtime()
            // Never during a round or on a round's result, the last one included.
            assertFalse(exists("badge_ceremony"))
            compose.runOnIdle { viewModel().nextRound() }
        }
        compose.waitUntil(LOAD_TIMEOUT_MS) { viewModel().state.value.phase == GamePhase.GameComplete }
        // The final results first, while the result cue still plays.
        assertFalse(exists("badge_ceremony"))
        compose.waitUntil(CUE_TIMEOUT_MS) { exists("badge_ceremony") }
        assertTrue(SystemClock.elapsedRealtime() - lastResultAt >= FAILURE_CUE_MIN_MS)
        finishAndContinue(listOf(Badge.FIRST_DOODLE, Badge.LIGHTNING))
        assertEquals(GamePhase.GameComplete, viewModel().state.value.phase)
        assertTrue(repository().load().unseen.isEmpty())
    }

    @Test
    fun homeReplaysAMissedCeremony() {
        // The test clock would otherwise race through the ceremony while the test waits; hold it at the sketch.
        compose.mainClock.autoAdvance = false
        compose.runOnIdle {
            repository().save(unseen)
            BadgeCeremonies.isEnabled = true
        }
        compose.waitUntil(LOAD_TIMEOUT_MS) {
            compose.mainClock.advanceTimeByFrame()
            exists("badge_ceremony")
        }
        compose.mainClock.advanceTimeBy(SKETCH_MS)
        assertEquals(AppRoute.Home, viewModel().state.value.route)
        // A small screen with large text may scroll; BadgeCeremonyLayoutTest checks the sizes that must fit.
        compose.onNodeWithTag("ceremony_headline").performScrollTo().assertIsDisplayed()
        compose.onNodeWithTag("ceremony_hat", useUnmergedTree = true).performScrollTo().assertIsDisplayed()
        compose.onNodeWithTag("ceremony_skip").performScrollTo().assertIsDisplayed().performClick()
        compose.mainClock.autoAdvance = true
        finishAndContinue(listOf(Badge.FIRST_DOODLE, Badge.LIGHTNING))
        assertTrue(repository().load().unseen.isEmpty())
        compose.onNodeWithTag(testTag = "new_badges_dot", useUnmergedTree = true).assertDoesNotExist()
    }

    @Test
    fun ceremonyWaitsForAnOpenDialog() {
        val dialog = showCoveringDialog()
        compose.waitUntil(LOAD_TIMEOUT_MS) { compose.runOnUiThread { !compose.activity.hasWindowFocus() } }
        compose.runOnIdle {
            repository().save(unseen)
            BadgeCeremonies.isEnabled = true
        }
        // Time enough for the saved badges to reach Home, where nothing else holds the ceremony back.
        SystemClock.sleep(COVERED_WAIT_MS)
        compose.waitForIdle()
        assertFalse(exists("badge_ceremony"))
        compose.runOnUiThread { dialog.dismiss() }
        compose.waitUntil(CEREMONY_TIMEOUT_MS) { exists("badge_ceremony") }
        finishAndContinue(listOf(Badge.FIRST_DOODLE, Badge.LIGHTNING))
        assertTrue(repository().load().unseen.isEmpty())
    }

    @Test
    fun coveredCeremonyPlaysAgain() {
        // Held at the sketch, so the ceremony is still running when the dialog opens over it.
        compose.mainClock.autoAdvance = false
        compose.runOnIdle {
            repository().save(unseen)
            BadgeCeremonies.isEnabled = true
        }
        // The ceremony plays once its own window has the focus; only then can a dialog cover it. The game's window can
        // lose the focus earlier, as on a tablet, and a dialog opened then rightly holds the ceremony back unplayed.
        compose.waitUntil(LOAD_TIMEOUT_MS) {
            compose.mainClock.advanceTimeByFrame()
            isWindowFocused("badge_ceremony")
        }
        compose.mainClock.advanceTimeBy(SKETCH_MS)
        val dialog = showCoveringDialog()
        compose.waitUntil(LOAD_TIMEOUT_MS) {
            compose.mainClock.advanceTimeByFrame()
            !exists("badge_ceremony")
        }
        assertEquals(unseen.unseen, repository().load().unseen)
        compose.mainClock.autoAdvance = true
        compose.runOnUiThread { dialog.dismiss() }
        compose.waitUntil(CEREMONY_TIMEOUT_MS) { exists("badge_ceremony") }
        finishAndContinue(listOf(Badge.FIRST_DOODLE, Badge.LIGHTNING))
        assertTrue(repository().load().unseen.isEmpty())
    }

    // Every dialog of the game, like the guess history or the end-game question, opens a window of its own. This one
    // does too, on phones and tablets alike.
    private fun showCoveringDialog(): Dialog = compose.runOnUiThread {
        Dialog(compose.activity).apply {
            setContentView(TextView(context))
            show()
        }
    }

    // Whether the window that shows [tag] has the focus. Each dialog has a window of its own.
    private fun isWindowFocused(tag: String): Boolean = compose.runOnUiThread {
        WindowInspector.getGlobalWindowViews().any { it.hasWindowFocus() && it.shows(tag) }
    }

    // The end shows every pin on the hat and names them for TalkBack; Continue closes the ceremony.
    private fun finishAndContinue(badges: List<Badge>) {
        compose.waitUntil(CEREMONY_TIMEOUT_MS) { exists("ceremony_continue") }
        compose.onNodeWithTag("ceremony_recap", useUnmergedTree = true).performScrollTo().assertIsDisplayed()
        val announcement =
            compose
                .onNodeWithTag("ceremony_headline")
                .fetchSemanticsNode()
                .config
                .getOrNull(SemanticsProperties.ContentDescription)
                .orEmpty()
                .joinToString()
        badges.forEach { badge ->
            assertTrue(announcement, announcement.contains(compose.activity.getString(badge.title)))
            compose.onNodeWithTag("hat_pin_${badge.name.lowercase()}", useUnmergedTree = true).assertExists()
        }
        compose.onNodeWithTag("ceremony_badge_count").performScrollTo().assertIsDisplayed()
        compose.onNodeWithTag("ceremony_continue").performScrollTo().assertIsDisplayed().performClick()
        compose.waitUntil(CEREMONY_TIMEOUT_MS) { !exists("badge_ceremony") }
    }

    private companion object {
        const val LOAD_TIMEOUT_MS = 60_000L
        const val CUE_TIMEOUT_MS = 30_000L
        const val CEREMONY_TIMEOUT_MS = 30_000L
        // round_failure.mp3 is 15 s long; the ceremony waits for its end.
        const val FAILURE_CUE_MIN_MS = 10_000L
        const val LENGTH_TOLERANCE_MS = 60f
        const val COVERED_WAIT_MS = 2_000L
        // Inside the first pin's sketch, before its colour.
        const val SKETCH_MS = 1_000L
    }
}

// Whether a Compose root in this view's window holds a node tagged [tag].
private fun View.shows(tag: String): Boolean =
    when (this) {
        is ViewRootForTest ->
            semanticsOwner.getAllSemanticsNodes(mergingEnabled = false).any {
                it.config.getOrNull(SemanticsProperties.TestTag) == tag
            }
        is ViewGroup -> (0 until childCount).any { getChildAt(it).shows(tag) }
        else -> false
    }
