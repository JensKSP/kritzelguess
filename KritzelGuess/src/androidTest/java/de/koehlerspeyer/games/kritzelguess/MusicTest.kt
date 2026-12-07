/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess

import android.app.UiAutomation
import android.content.pm.ActivityInfo
import android.content.res.Configuration
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.provider.Settings
import android.view.Surface
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.core.content.edit
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class MusicTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()

    @Test
    fun tracksDecode() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val attributes =
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_GAME)
                .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                .build()
        listOf(R.raw.menu_music, R.raw.gameplay_music, R.raw.round_success, R.raw.round_failure).forEach { resource ->
            val player = MediaPlayer.create(context, resource, attributes, 0)
            assertTrue("Music resource $resource did not decode", player != null && player.duration > 0)
            player?.release()
        }
    }

    @Test
    fun musicSettingSurvivesRecreation() {
        compose.activity.getSharedPreferences("audio", 0).edit(commit = true) {
            putBoolean("music_enabled", false)
        }
        compose.activityRule.scenario.recreate()
        compose.onNodeWithTag("music_toggle").assertIsOff().performClick().assertIsOn()
        compose.activityRule.scenario.recreate()
        compose.onNodeWithTag("music_toggle").assertIsOn()
    }

    @Test
    fun orientationKeepsMusic() {
        val original = compose.activity
        val configuration = original.resources.configuration
        val orientation = configuration.orientation
        val isPhone = configuration.smallestScreenWidthDp < 600
        val rotation = requireNotNull(original.display).rotation
        val isRotationLocked =
            Settings.System.getInt(original.contentResolver, Settings.System.ACCELEROMETER_ROTATION, 0) == 0
        val automation = InstrumentationRegistry.getInstrumentation().uiAutomation
        val targetRotation =
            when (rotation) {
                Surface.ROTATION_0,
                Surface.ROTATION_180 -> UiAutomation.ROTATION_FREEZE_90
                else -> UiAutomation.ROTATION_FREEZE_0
            }
        // Exercise the system rotation while the same game and music controller stay alive.
        try {
            assertTrue(automation.setRotation(targetRotation))
            if (isPhone) {
                compose.waitForIdle()
                assertEquals(ActivityInfo.SCREEN_ORIENTATION_PORTRAIT, original.requestedOrientation)
                assertEquals(Configuration.ORIENTATION_PORTRAIT, original.resources.configuration.orientation)
            } else {
                assertEquals(ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED, original.requestedOrientation)
                compose.waitUntil(5000) { original.resources.configuration.orientation != orientation }
            }
            compose.runOnIdle { assertSame(original, compose.activity) }
        } finally {
            automation.setRotation(if (isRotationLocked) rotation else UiAutomation.ROTATION_UNFREEZE)
        }
    }
}
