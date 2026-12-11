/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess

import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.os.SystemClock
import androidx.activity.compose.setContent
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.lifecycle.ViewModelProvider
import de.koehlerspeyer.games.kritzelguess.game.GameState
import de.koehlerspeyer.games.kritzelguess.game.GameViewModel
import de.koehlerspeyer.games.kritzelguess.ui.GameMusicController
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test

class MusicPlaybackPositionTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()

    @Before
    fun isolatePlayback() {
        // Dispose the app's audio owner before testing a controller through real platform focus.
        compose.runOnIdle { compose.activity.setContent {} }
        compose.waitForIdle()
    }

    @After
    fun clearSavedGame() {
        compose.runOnIdle {
            ViewModelProvider(compose.activity)[GameViewModel::class.java].clearSavedSession()
        }
    }

    @Test
    fun pauseAndBackgroundSeek() = withPlayingTrack { music ->
        val beforePause = awaitPlayback(music)
        compose.runOnIdle {
            music.update(GameState(isPaused = true), enabled = true)
            assertNull(music.currentLoopPositionMs)
        }
        var resumedAt = SystemClock.uptimeMillis()
        compose.runOnIdle { music.update(GameState(isPaused = false), enabled = true) }
        assertContinues(music, beforePause, resumedAt)

        val beforeBackground = position(music)
        compose.runOnIdle {
            music.setForeground(false)
            assertNull(music.currentLoopPositionMs)
        }
        resumedAt = SystemClock.uptimeMillis()
        compose.runOnIdle { music.setForeground(true) }
        assertContinues(music, beforeBackground, resumedAt)
    }

    @Test
    fun transientFocusContinuesTrack() {
        val manager = compose.activity.getSystemService(AudioManager::class.java)
        val interruption =
            AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT)
                .setAudioAttributes(
                    AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ASSISTANCE_NAVIGATION_GUIDANCE).build(),
                )
                .build()
        try {
            withPlayingTrack { music ->
                val beforeLoss = awaitPlayback(music)
                compose.runOnIdle {
                    assertEquals(AudioManager.AUDIOFOCUS_REQUEST_GRANTED, manager.requestAudioFocus(interruption))
                }
                compose.waitUntil(5_000) { position(music) == -1 }
                compose.runOnIdle { music.update(GameState(isPaused = false), enabled = true) }
                val resumedAt = SystemClock.uptimeMillis()
                compose.runOnIdle { manager.abandonAudioFocusRequest(interruption) }
                assertContinues(music, beforeLoss, resumedAt)
            }
        } finally {
            compose.runOnIdle { manager.abandonAudioFocusRequest(interruption) }
        }
    }

    private fun withPlayingTrack(block: (GameMusicController) -> Unit) {
        val music = compose.runOnIdle {
            // The finally block closes on main after the asynchronous focus callbacks finish.
            @Suppress("MissingUseCall") val controller = GameMusicController(compose.activity)
            controller.update(GameState(isPaused = false), enabled = true)
            controller
        }
        try {
            block(music)
        } finally {
            compose.runOnIdle { music.close() }
        }
    }

    private fun position(music: GameMusicController): Int = compose.runOnIdle { music.currentLoopPositionMs ?: -1 }

    private fun awaitPlayback(music: GameMusicController): Int {
        compose.waitUntil(10_000) { position(music) >= 3_000 }
        return position(music)
    }

    private fun assertContinues(music: GameMusicController, saved: Int, resumedAt: Long) {
        val minimum = saved - 250
        compose.waitUntil(1_000) { position(music) >= minimum }
        // A restart from zero cannot naturally reach the saved position within this interval.
        assertTrue("Playback restarted instead of seeking", SystemClock.uptimeMillis() - resumedAt < minimum)
        val resumedPosition = position(music)
        compose.waitUntil(1_000) { position(music) > resumedPosition + 100 }
    }
}
