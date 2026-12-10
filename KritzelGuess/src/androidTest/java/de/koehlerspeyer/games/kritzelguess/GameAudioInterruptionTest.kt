/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess

import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import de.koehlerspeyer.games.kritzelguess.game.AppRoute
import de.koehlerspeyer.games.kritzelguess.game.GamePhase
import de.koehlerspeyer.games.kritzelguess.game.GameState
import de.koehlerspeyer.games.kritzelguess.game.RoundOutcome
import de.koehlerspeyer.games.kritzelguess.game.RoundResult
import de.koehlerspeyer.games.kritzelguess.ui.GameAudioFocus
import de.koehlerspeyer.games.kritzelguess.ui.GameMusicController
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class GameAudioInterruptionTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()

    @Test
    fun deniedAndBackgroundAudio() {
        compose.runOnIdle {
            val focus = TestFocus()
            var change: (Boolean) -> Unit = {}
            GameMusicController(compose.activity) { callback ->
                    change = callback
                    focus
                }
                .use { music ->
                    val drawing =
                        GameState(
                            route = AppRoute.Game,
                            phase = GamePhase.Drawing,
                            isPaused = false,
                            isNetworkGame = true,
                        )
                    music.update(drawing, enabled = true)
                    assertNull(music.currentLoopResource)
                    focus.isGranted = true
                    music.update(drawing, enabled = true)
                    assertEquals(R.raw.gameplay_music, music.currentLoopResource)
                    focus.isGranted = false
                    change(false)
                    assertNull(music.currentLoopResource)
                    focus.isGranted = true
                    change(true)
                    assertEquals(R.raw.gameplay_music, music.currentLoopResource)
                    music.setForeground(false)
                    assertNull(music.currentLoopResource)
                    assertTrue(focus.abandoned > 0)
                    val result =
                        RoundResult(
                            target = "cat",
                            elapsedMilliseconds = 4_000,
                            points = 900,
                            outcome = RoundOutcome.RECOGNIZED,
                        )
                    music.update(drawing.copy(phase = GamePhase.Recognized, roundResults = listOf(result)), true)
                    music.announceConnectionDefeat("background-loss", true)
                    music.wrongGuess()
                    assertNull(music.currentCueResource)
                    assertEquals(0L, music.cueStartCount)
                    music.setForeground(true)
                    assertEquals(0L, music.cueStartCount)
                }
        }
    }

    @Test
    fun permanentFocusStaysYielded() {
        val manager = compose.activity.getSystemService(AudioManager::class.java)
        val interruption = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN).build()
        var music: GameMusicController? = null
        try {
            compose.runOnIdle {
                // Closed on main in finally after the platform callback has been observed.
                @Suppress("MissingUseCall") val controller = GameMusicController(compose.activity)
                music = controller
                controller.update(GameState(isPaused = false), enabled = true)
                assertEquals(R.raw.menu_music, controller.currentLoopResource)
                assertEquals(AudioManager.AUDIOFOCUS_REQUEST_GRANTED, manager.requestAudioFocus(interruption))
            }
            compose.waitUntil(5_000) { music?.currentLoopResource == null }
            compose.runOnIdle {
                val controller = requireNotNull(music)
                controller.update(GameState(route = AppRoute.Game, phase = GamePhase.Drawing, isPaused = false), true)
                assertNull(controller.currentLoopResource)
                manager.abandonAudioFocusRequest(interruption)
                controller.setForeground(false)
                controller.setForeground(true)
                assertEquals(R.raw.gameplay_music, controller.currentLoopResource)
            }
        } finally {
            compose.runOnIdle {
                manager.abandonAudioFocusRequest(interruption)
                music?.close()
            }
        }
    }

    @Test
    fun transientAudioFocus() {
        val manager = compose.activity.getSystemService(AudioManager::class.java)
        val interruption =
            AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT)
                .setAudioAttributes(
                    AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ASSISTANCE_NAVIGATION_GUIDANCE).build(),
                )
                .build()
        var music: GameMusicController? = null
        try {
            compose.runOnIdle {
                // Closed on main in finally, after asynchronous platform focus callbacks finish.
                @Suppress("MissingUseCall") val controller = GameMusicController(compose.activity)
                music = controller
                controller.update(GameState(isPaused = false), enabled = true)
                assertEquals(R.raw.menu_music, controller.currentLoopResource)
                assertEquals(AudioManager.AUDIOFOCUS_REQUEST_GRANTED, manager.requestAudioFocus(interruption))
            }
            compose.waitUntil(5_000) { music?.currentLoopResource == null }
            compose.runOnIdle { manager.abandonAudioFocusRequest(interruption) }
            compose.waitUntil(5_000) { music?.currentLoopResource == R.raw.menu_music }
        } finally {
            compose.runOnIdle {
                manager.abandonAudioFocusRequest(interruption)
                music?.close()
            }
        }
    }
}

private class TestFocus : GameAudioFocus {
    var isGranted = false
    var abandoned = 0

    override fun request() = isGranted

    override fun abandon() {
        abandoned++
    }
}
