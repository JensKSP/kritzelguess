/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess

import android.Manifest
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.os.SystemClock
import androidx.activity.compose.setContent
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.lifecycle.ViewModelProvider
import androidx.test.platform.app.InstrumentationRegistry
import de.koehlerspeyer.games.kritzelguess.game.AppRoute
import de.koehlerspeyer.games.kritzelguess.game.GamePhase
import de.koehlerspeyer.games.kritzelguess.game.GameState
import de.koehlerspeyer.games.kritzelguess.game.GameViewModel
import de.koehlerspeyer.games.kritzelguess.game.RoundOutcome
import de.koehlerspeyer.games.kritzelguess.game.RoundResult
import de.koehlerspeyer.games.kritzelguess.ui.AudioFocusOwner
import de.koehlerspeyer.games.kritzelguess.ui.FocusChange
import de.koehlerspeyer.games.kritzelguess.ui.GameMusicController
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test

class GameAudioInterruptionTest {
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
    fun deniedAndBackgroundAudio() {
        compose.runOnIdle {
            val focus = TestFocus()
            var change: (FocusChange) -> Unit = {}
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
                    change(FocusChange.PAUSED)
                    assertNull(music.currentLoopResource)
                    focus.isGranted = true
                    change(FocusChange.RESUMED)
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
                    music.announceConnectionDefeat("background-loss")
                    music.wrongGuess()
                    assertEquals(0L, music.wrongGuessStartCount)
                    assertNull(music.currentCueResource)
                    assertEquals(0L, music.cueStartCount)
                    music.setForeground(true)
                    assertEquals(0L, music.cueStartCount)
                }
        }
    }

    @Test
    fun ceremonyHoldKeepsFocus() {
        compose.runOnIdle {
            val focus = TestFocus().apply { isGranted = true }
            var change: (FocusChange) -> Unit = {}
            GameMusicController(compose.activity) { callback ->
                    change = callback
                    focus
                }
                .use { music ->
                    val menu = GameState(isPaused = false)
                    music.update(menu, enabled = true)
                    val abandoned = focus.abandoned
                    music.holdLoop(true)
                    // The loop stops, but the game keeps its focus, so an interruption still reaches it.
                    assertNull(music.currentLoopResource)
                    assertEquals(abandoned, focus.abandoned)
                    focus.isPaused = true
                    change(FocusChange.PAUSED)
                    assertTrue(music.isInterrupted)
                    focus.isPaused = false
                    change(FocusChange.RESUMED)
                    assertNull(music.currentLoopResource)
                    music.holdLoop(false)
                    assertEquals(R.raw.menu_music, music.currentLoopResource)
                    assertEquals(abandoned, focus.abandoned)
                }
        }
    }

    @Test
    fun oldHoldLeavesNewOwner() {
        compose.runOnIdle {
            val menu = GameState(isPaused = false)
            GameMusicController(compose.activity) { TestFocus().apply { isGranted = true } }
                .use { old ->
                    old.update(menu, enabled = true)
                    old.holdLoop(true)
                    GameMusicController(compose.activity) { TestFocus().apply { isGranted = true } }
                        .use { recreated ->
                            recreated.update(menu, enabled = true)
                            // The recreated screen's controller has taken over; the old ceremony's end leaves its
                            // music.
                            old.holdLoop(false)
                            assertEquals(R.raw.menu_music, recreated.currentLoopResource)
                            assertNull(old.currentLoopResource)
                        }
                }
        }
    }

    @Test
    fun mutedPauseReleasesFocus() {
        compose.runOnIdle {
            val focus = TestFocus().apply { isGranted = true }
            var change: (FocusChange) -> Unit = {}
            GameMusicController(compose.activity) { callback ->
                    change = callback
                    focus
                }
                .use { music ->
                    val menu = GameState(isPaused = false)
                    music.update(menu, enabled = true)
                    assertEquals(R.raw.menu_music, music.currentLoopResource)
                    focus.isPaused = true
                    change(FocusChange.PAUSED)
                    music.update(menu, enabled = false)
                    val abandoned = focus.abandoned
                    focus.isPaused = false
                    change(FocusChange.RESUMED)
                    assertNull(music.currentLoopResource)
                    assertEquals(abandoned + 1, focus.abandoned)
                }
        }
    }

    @Test
    fun callStopsGameSounds() {
        val automation = InstrumentationRegistry.getInstrumentation().uiAutomation
        val manager = compose.activity.getSystemService(AudioManager::class.java)
        val result =
            RoundResult(target = "cat", elapsedMilliseconds = 4_000, points = 900, outcome = RoundOutcome.RECOGNIZED)
        val drawing = GameState(route = AppRoute.Game, phase = GamePhase.Drawing, isPaused = false)
        val recognized = drawing.copy(phase = GamePhase.Recognized, roundResults = listOf(result))
        val focus = TestFocus().apply { isGranted = true }
        var music: GameMusicController? = null
        // The app does not ask for this permission; the test borrows it to start a call-like audio mode.
        automation.adoptShellPermissionIdentity(Manifest.permission.MODIFY_AUDIO_SETTINGS)
        try {
            compose.runOnIdle {
                @Suppress("MissingUseCall") val controller = GameMusicController(compose.activity) { focus }
                music = controller
                controller.update(drawing, enabled = false)
                controller.update(recognized, enabled = false)
                assertEquals(R.raw.round_success, controller.currentCueResource)
                manager.mode = AudioManager.MODE_IN_COMMUNICATION
            }
            compose.waitUntil(5_000) { music?.currentCueResource == null }
            compose.runOnIdle {
                val controller = requireNotNull(music)
                // A badge ceremony waits for the call to end.
                assertTrue(controller.isInterrupted)
                controller.wrongGuess()
                assertEquals(0L, controller.wrongGuessStartCount)
                // A call app that takes no focus leaves the loop playing. The round's end then frees that focus.
                controller.update(drawing, enabled = true)
                assertEquals(R.raw.gameplay_music, controller.currentLoopResource)
                val abandoned = focus.abandoned
                controller.update(recognized.copy(roundResults = listOf(result, result)), enabled = true)
                assertNull(controller.currentCueResource)
                assertEquals(abandoned + 1, focus.abandoned)
            }
            compose.runOnIdle { manager.mode = AudioManager.MODE_NORMAL }
            compose.waitUntil(5_000) { music?.isInterrupted == false }
        } finally {
            compose.runOnIdle {
                manager.mode = AudioManager.MODE_NORMAL
                music?.close()
            }
            automation.dropShellPermissionIdentity()
        }
    }

    @Test fun transientTickResumesMusic() = verifyTransientUpdates(isBeepPending = false)

    @Test fun transientBeepResumesMusic() = verifyTransientUpdates(isBeepPending = true)

    private fun verifyTransientUpdates(isBeepPending: Boolean) {
        val manager = compose.activity.getSystemService(AudioManager::class.java)
        val interruption =
            AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT)
                .setAudioAttributes(
                    AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ASSISTANCE_NAVIGATION_GUIDANCE).build(),
                )
                .build()
        val drawing = GameState(route = AppRoute.Game, phase = GamePhase.Drawing, isPaused = false)
        var music: GameMusicController? = null
        var cleanupAfter = 0L
        try {
            compose.runOnIdle {
                // Closed on main in finally, after asynchronous platform focus callbacks finish.
                @Suppress("MissingUseCall") val controller = GameMusicController(compose.activity)
                music = controller
                controller.update(drawing, enabled = true)
                assertEquals(R.raw.gameplay_music, controller.currentLoopResource)
                assertTrue(controller.isLoopPlaying)
                if (isBeepPending) {
                    controller.wrongGuess()
                    cleanupAfter = SystemClock.elapsedRealtime() + 500
                }
                assertEquals(AudioManager.AUDIOFOCUS_REQUEST_GRANTED, manager.requestAudioFocus(interruption))
            }
            compose.waitUntil(5_000) { music?.currentLoopResource == null }
            // A beep from before the interruption must not change focus after it ends.
            if (isBeepPending) compose.waitUntil(5_000) { SystemClock.elapsedRealtime() >= cleanupAfter }
            compose.runOnIdle {
                val controller = requireNotNull(music)
                controller.update(drawing.copy(elapsedMilliseconds = 1_000), enabled = true)
                assertNull(controller.currentLoopResource)
                assertFalse(controller.isLoopPlaying)
                controller.announceConnectionDefeat("during-call")
                assertNull(controller.currentCueResource)
                val beeps = controller.wrongGuessStartCount
                controller.wrongGuess()
                assertEquals(beeps, controller.wrongGuessStartCount)
                controller.update(drawing.copy(elapsedMilliseconds = 2_000), enabled = true)
                manager.abandonAudioFocusRequest(interruption)
            }
            compose.waitUntil(5_000) { music?.currentLoopResource == R.raw.gameplay_music }
            compose.runOnIdle { assertTrue(requireNotNull(music).isLoopPlaying) }
        } finally {
            compose.runOnIdle {
                manager.abandonAudioFocusRequest(interruption)
                music?.close()
            }
        }
    }

    @Test
    fun permanentFocusNeedsForeground() {
        val manager = compose.activity.getSystemService(AudioManager::class.java)
        val interruption =
            AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
                .setAudioAttributes(
                    AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).build(),
                )
                .build()
        var music: GameMusicController? = null
        try {
            compose.runOnIdle {
                @Suppress("MissingUseCall") val controller = GameMusicController(compose.activity)
                music = controller
                controller.update(GameState(isPaused = false), enabled = true)
                assertEquals(R.raw.menu_music, controller.currentLoopResource)
                controller.wrongGuess()
                assertEquals(AudioManager.AUDIOFOCUS_REQUEST_GRANTED, manager.requestAudioFocus(interruption))
            }
            compose.waitUntil(5_000) { music?.currentLoopResource == null }
            // Let the pending tone's idle-focus callback run after the permanent loss.
            val afterToneRelease = SystemClock.uptimeMillis() + 300
            compose.waitUntil(5_000) { SystemClock.uptimeMillis() >= afterToneRelease }
            compose.runOnIdle {
                manager.abandonAudioFocusRequest(interruption)
                music?.update(GameState(isPaused = false), enabled = true)
                assertNull(music?.currentLoopResource)
                music?.update(GameState(isPaused = false), enabled = true, isLoopAllowed = false)
                music?.update(GameState(isPaused = false), enabled = true)
                assertNull(music?.currentLoopResource)
                music?.update(GameState(isPaused = true), enabled = true)
                music?.update(GameState(isPaused = false), enabled = true)
                assertNull(music?.currentLoopResource)
                music?.setForeground(false)
                music?.setForeground(true)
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

private class TestFocus : AudioFocusOwner {
    var isGranted = false
    var abandoned = 0

    override var isPaused = false

    override fun acquire() = isGranted

    override fun end() {
        abandoned++
    }

    override fun beginForeground() = Unit
}
