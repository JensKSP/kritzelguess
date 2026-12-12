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
import org.junit.Before
import org.junit.Rule
import org.junit.Test

class PermanentAudioFocusTest {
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
    fun idleCleanupPreservesYield() = verifyPermanentLoss { music ->
        music.update(GameState(isPaused = false), enabled = true, isLoopAllowed = false)
    }

    @Test
    fun inGamePausePreservesYield() = verifyPermanentLoss { music ->
        music.update(GameState(isPaused = true), enabled = true)
    }

    @Test fun beepCleanupPreservesYield() = verifyPermanentLoss(isBeepPending = true) {}

    private fun verifyPermanentLoss(
        isBeepPending: Boolean = false,
        cleanup: (GameMusicController) -> Unit,
    ) {
        val manager = compose.activity.getSystemService(AudioManager::class.java)
        val interruption =
            AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
                .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).build())
                .build()
        var music: GameMusicController? = null
        var cleanupAfter = Long.MAX_VALUE
        try {
            compose.runOnIdle {
                @Suppress("MissingUseCall") val controller = GameMusicController(compose.activity)
                music = controller
                controller.update(GameState(isPaused = false), enabled = true)
                assertEquals(R.raw.menu_music, controller.currentLoopResource)
                if (isBeepPending) {
                    controller.wrongGuess()
                    cleanupAfter = SystemClock.elapsedRealtime() + 500
                }
                assertEquals(AudioManager.AUDIOFOCUS_REQUEST_GRANTED, manager.requestAudioFocus(interruption))
            }
            compose.waitUntil(5_000) { music?.currentLoopResource == null }
            // Let a 140 ms beep from before the loss finish; it must not reclaim focus.
            if (isBeepPending) compose.waitUntil(5_000) { SystemClock.elapsedRealtime() >= cleanupAfter }
            compose.runOnIdle {
                val controller = requireNotNull(music)
                manager.abandonAudioFocusRequest(interruption)
                cleanup(controller)
                controller.setForeground(true) // A repeated foreground notification must not reset the loss.
                controller.update(GameState(isPaused = false), enabled = true)
                assertNull(controller.currentLoopResource)
                // Game sounds still play over the other app's music, without taking focus back.
                controller.wrongGuess()
                assertEquals(if (isBeepPending) 2L else 1L, controller.wrongGuessStartCount)
                controller.update(GameState(isPaused = false), enabled = true)
                assertNull(controller.currentLoopResource)
                controller.setForeground(false)
                controller.setForeground(true)
            }
            compose.waitUntil(5_000) { music?.currentLoopResource == R.raw.menu_music }
        } finally {
            compose.runOnIdle {
                manager.abandonAudioFocusRequest(interruption)
                music?.close()
            }
        }
    }
}
