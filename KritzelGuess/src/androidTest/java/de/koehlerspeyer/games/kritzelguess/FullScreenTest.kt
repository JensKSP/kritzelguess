/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess

import android.content.pm.PackageManager
import android.os.SystemClock
import android.view.WindowInsets
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.espresso.Espresso.pressBack
import org.junit.Assert.assertFalse
import org.junit.Assume.assumeFalse
import org.junit.Before
import org.junit.Rule
import org.junit.Test

/** The system bars stay away on every screen and behind every window, so the game never jumps. */
class FullScreenTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()

    @Before
    fun waitForTheGame() {
        assumeFalse(compose.activity.packageManager.hasSystemFeature(PackageManager.FEATURE_PC))
        compose.waitUntil(WAIT_MS) { !hasBars() }
    }

    @Test
    fun barsNeverComeBack() {
        assertCalm("Home")
        compose.openOptions()
        assertCalm("the options")
        open("language_setting", shows = "language_system")
        assertCalm("the languages")
        pressBack()
        open("game_reset", shows = "game_reset_dialog")
        assertCalm("a dialog")
        pressBack()
        assertCalm("the options again")
        pressBack()
        assertCalm("Home again")
        open("play", shows = "journey_map")
        assertCalm("the journey")
    }

    private fun open(tag: String, shows: String) {
        compose.onNodeWithTag(tag).performScrollTo().performClick()
        compose.waitUntil(WAIT_MS) { compose.onAllNodesWithTag(shows).fetchSemanticsNodes().isNotEmpty() }
    }

    // Android tells the game only a moment later about the bars that a new window brings.
    private fun assertCalm(place: String) {
        val end = SystemClock.elapsedRealtime() + LOOK_MS
        while (SystemClock.elapsedRealtime() < end) {
            compose.waitForIdle()
            assertFalse("The bars show at $place", hasBars())
            SystemClock.sleep(FRAME_MS)
        }
    }

    private fun hasBars(): Boolean = compose.runOnUiThread {
        val insets = compose.activity.window.decorView.rootWindowInsets
        listOf(WindowInsets.Type.statusBars(), WindowInsets.Type.navigationBars()).any {
            insets?.isVisible(it) != false
        }
    }
}

private const val WAIT_MS = 10_000L
private const val LOOK_MS = 700L
private const val FRAME_MS = 16L
