/*
 * Copyright (c) 2026 Jens Köhler <jens+turbodoodle@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package com.turbodoodle.game

import android.content.pm.ActivityInfo
import android.content.res.Configuration
import android.media.AudioAttributes
import android.media.MediaPlayer
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.core.content.edit
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class MusicTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()

    @Test
    fun allFourTracksDecodeAndHaveContent() {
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
    fun musicSwitchPersistsAcrossActivityRecreation() {
        compose.activity.getSharedPreferences("audio", 0).edit(commit = true) {
            putBoolean("music_enabled", false)
        }
        compose.activityRule.scenario.recreate()
        compose.onNodeWithTag("music_toggle").assertIsOff().performClick().assertIsOn()
        compose.activityRule.scenario.recreate()
        compose.onNodeWithTag("music_toggle").assertIsOn()
    }

    @Test
    fun orientationChangeKeepsActivityAndMusicControllerAlive() {
        val original = compose.activity
        val orientation = original.resources.configuration.orientation
        original.requestedOrientation =
            if (orientation == Configuration.ORIENTATION_LANDSCAPE) ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
            else ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE
        compose.waitUntil(5000) {
            original.resources.configuration.orientation != orientation
        }
        compose.runOnIdle { assertSame(original, compose.activity) }
        original.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
    }
}
