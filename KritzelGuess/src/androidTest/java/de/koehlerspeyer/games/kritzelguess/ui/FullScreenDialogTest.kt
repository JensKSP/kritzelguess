/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui

import android.content.pm.PackageManager
import android.os.SystemClock
import android.view.WindowInsets
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.window.DialogProperties
import androidx.core.view.WindowCompat
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeFalse
import org.junit.Rule
import org.junit.Test

/** A window that fills the screen decides about the system bars itself, like the one for a new badge. */
class FullScreenDialogTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    private var isShown by mutableStateOf(false)

    @Test
    fun wideWindowKeepsTheBarsAway() {
        val activity = compose.activity
        assumeFalse(activity.packageManager.hasSystemFeature(PackageManager.FEATURE_PC))
        activity.runOnUiThread { activity.window.decorView.hideSystemBars() }
        compose.setContent {
            if (isShown) {
                val properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
                FullScreenDialog(onDismissRequest = {}, properties = properties) {
                    Box(Modifier.fillMaxSize().testTag("window"))
                }
            }
        }
        compose.waitUntil(WAIT_MS) { !hasBars() }
        listOf(true, false, true).forEach { next ->
            compose.runOnIdle { isShown = next }
            val end = SystemClock.elapsedRealtime() + LOOK_MS
            while (SystemClock.elapsedRealtime() < end) {
                assertFalse("The bars come back", hasBars())
                SystemClock.sleep(FRAME_MS)
            }
        }
        compose.onNodeWithTag("window").assertIsDisplayed()
    }

    @Test
    fun passingBarsTakeNoRoom() {
        val activity = compose.activity
        assumeFalse(activity.packageManager.hasSystemFeature(PackageManager.FEATURE_PC))
        activity.runOnUiThread { WindowCompat.setDecorFitsSystemWindows(activity.window, false) }
        compose.mainClock.autoAdvance = false
        compose.setContent { Box(Modifier.fillMaxSize().windowInsetsPadding(gameInsets()).testTag("content")) }
        compose.mainClock.advanceTimeBy(PASSING_MS)
        assertTrue(hasBars())
        val height = contentHeight()
        // Where they cannot be hidden, the game makes room for them after all.
        compose.mainClock.advanceTimeBy(STAYING_MS)
        assertTrue("The bars cover the game", contentHeight() < height)
        activity.runOnUiThread { activity.window.decorView.hideSystemBars() }
        // Android fades them out in its own time.
        compose.waitUntil("The room comes back with the full screen", WAIT_MS) {
            compose.mainClock.advanceTimeByFrame()
            contentHeight() == height
        }
    }

    private fun contentHeight() = compose.onNodeWithTag("content").fetchSemanticsNode().boundsInRoot.height

    private fun hasBars(): Boolean = compose.runOnUiThread {
        val insets = compose.activity.window.decorView.rootWindowInsets
        listOf(WindowInsets.Type.statusBars(), WindowInsets.Type.navigationBars()).any {
            insets?.isVisible(it) != false
        }
    }
}

private const val WAIT_MS = 10_000L
private const val PASSING_MS = 500L
private const val STAYING_MS = 3_000L
private const val LOOK_MS = 1_000L
private const val FRAME_MS = 16L
