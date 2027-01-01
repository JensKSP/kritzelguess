/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess

import android.app.UiAutomation
import android.content.pm.ActivityInfo
import android.content.res.Configuration
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.os.SystemClock
import android.provider.Settings
import android.view.Surface
import androidx.activity.compose.setContent
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.core.content.edit
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import de.koehlerspeyer.games.kritzelguess.game.AppRoute
import de.koehlerspeyer.games.kritzelguess.game.GamePhase
import de.koehlerspeyer.games.kritzelguess.game.GameState
import de.koehlerspeyer.games.kritzelguess.game.RoundOutcome
import de.koehlerspeyer.games.kritzelguess.game.RoundResult
import de.koehlerspeyer.games.kritzelguess.ui.AudioFocusOwner
import de.koehlerspeyer.games.kritzelguess.ui.GameMusicController
import de.koehlerspeyer.games.kritzelguess.ui.MUSIC_RUSH_SPEED
import de.koehlerspeyer.games.kritzelguess.ui.campaign.StopMusic
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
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
        listOf(
                R.raw.menu_music,
                R.raw.gameplay_music,
                *StopMusic.values.toTypedArray(),
                R.raw.round_success,
                R.raw.round_failure,
                R.raw.countdown_tick,
            )
            .forEach { resource ->
                val player = MediaPlayer.create(context, resource, attributes, 0)
                assertTrue("Music resource $resource did not decode", player != null && player.duration > 0)
                player?.release()
            }
    }

    @Test
    fun musicSettingMutesOnlyLoops() {
        compose.runOnIdle {
            var focusRequests = 0
            val focus =
                object : AudioFocusOwner {
                    override val isPaused = false

                    override fun acquire(): Boolean {
                        focusRequests++
                        return true
                    }

                    override fun end() = Unit

                    override fun beginForeground() = Unit
                }
            GameMusicController(compose.activity) { focus }
                .use { music ->
                    val drawing = GameState(route = AppRoute.Game, phase = GamePhase.Drawing, isPaused = false)
                    music.update(state = drawing, enabled = false)
                    assertNull(music.currentLoopResource)
                    music.wrongGuess()
                    assertEquals(1L, music.wrongGuessStartCount)
                    val success =
                        RoundResult(
                            target = "cat",
                            elapsedMilliseconds = 3000,
                            points = 900,
                            outcome = RoundOutcome.RECOGNIZED,
                        )
                    val recognized = drawing.copy(phase = GamePhase.Recognized, roundResults = listOf(success))
                    music.update(state = recognized, enabled = false)
                    assertEquals(R.raw.round_success, music.currentCueResource)
                    music.announceConnectionDefeat(key = "match")
                    assertEquals(R.raw.round_failure, music.currentCueResource)
                    assertEquals(2L, music.cueStartCount)
                    // Game sounds leave other apps' music playing.
                    assertEquals(0, focusRequests)
                    music.setForeground(false)
                    music.wrongGuess()
                    assertEquals(1L, music.wrongGuessStartCount)
                }
        }
    }

    @Test
    fun musicPauseAndSettingStillApply() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        compose.runOnIdle {
            GameMusicController(context).use { music ->
                val drawing = GameState(route = AppRoute.Game, phase = GamePhase.Drawing, isPaused = false)
                music.update(state = drawing, enabled = true)
                assertEquals(R.raw.gameplay_music, music.currentLoopResource)
                music.update(state = drawing.copy(isPaused = true), enabled = true)
                assertNull(music.currentLoopResource)
                music.update(state = drawing, enabled = true)
                assertEquals(R.raw.gameplay_music, music.currentLoopResource)
                music.update(state = drawing, enabled = false)
                assertNull(music.currentLoopResource)
                assertNull(music.currentCueResource)
            }
        }
    }

    @Test
    fun journeyPlaceHasItsOwnLoop() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        compose.runOnIdle {
            GameMusicController(context).use { music ->
                val journey = GameState(route = AppRoute.Journey, isPaused = false)
                music.update(state = journey, enabled = true)
                assertEquals(R.raw.menu_music, music.currentLoopResource)
                music.setJourneyLoop(R.raw.journey_farm)
                assertEquals(R.raw.journey_farm, music.currentLoopResource)
                music.setForeground(false)
                assertNull(music.currentLoopResource)
                music.setForeground(true)
                assertEquals(R.raw.journey_farm, music.currentLoopResource)
                music.update(state = journey, enabled = false)
                assertNull(music.currentLoopResource)
                music.update(state = journey, enabled = true)
                // Outside the journey, its place has no say.
                music.update(state = journey.copy(route = AppRoute.Home), enabled = true)
                assertEquals(R.raw.menu_music, music.currentLoopResource)
                music.update(state = journey, enabled = true)
                music.setJourneyLoop(null)
                assertEquals(R.raw.menu_music, music.currentLoopResource)
            }
        }
    }

    @Test
    fun journeyResultHoldsItsLoop() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        compose.runOnIdle {
            GameMusicController(context).use { music ->
                val journey = GameState(route = AppRoute.Journey, isPaused = false)
                music.update(state = journey, enabled = true)
                music.setJourneyLoop(R.raw.journey_farm)
                music.announceJourneyResult(null)
                assertEquals(R.raw.journey_farm, music.currentLoopResource)
                music.announceJourneyResult(RoundOutcome.RECOGNIZED)
                assertEquals(R.raw.round_success, music.currentCueResource)
                assertNull(music.currentLoopResource)
                // The finished stop starts the sound again.
                music.announceJourneyResult(RoundOutcome.RECOGNIZED)
                assertEquals(2L, music.cueStartCount)
                assertNull(music.currentLoopResource)
                // The robot's voice changes only the volume.
                music.duckLoop(true)
                music.duckLoop(false)
                assertEquals(R.raw.round_success, music.currentCueResource)
                music.announceJourneyResult(null)
                assertNull(music.currentCueResource)
                assertEquals(R.raw.journey_farm, music.currentLoopResource)
                // The end of the time sounds as in the games.
                music.announceJourneyResult(RoundOutcome.TIMED_OUT)
                assertEquals(R.raw.round_failure, music.currentCueResource)
                assertNull(music.currentLoopResource)
                music.announceJourneyResult(null)
                assertNull(music.currentCueResource)
                assertEquals(R.raw.journey_farm, music.currentLoopResource)
                // Without music, the success is still heard.
                music.update(state = journey, enabled = false)
                music.announceJourneyResult(RoundOutcome.RECOGNIZED)
                assertEquals(R.raw.round_success, music.currentCueResource)
                assertNull(music.currentLoopResource)
                music.setForeground(false)
                music.setForeground(true)
                assertNull(music.currentCueResource)
            }
        }
    }

    @Test
    fun tickYieldsToOtherSounds() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        // The controller belongs to the main thread, so the finally block closes it there.
        @Suppress("MissingUseCall") val music = compose.runOnIdle { GameMusicController(context) }
        try {
            compose.waitUntil(LOAD_TIMEOUT_MS) { compose.runOnIdle { music.isTickReady } }
            compose.runOnIdle {
                // Ticks are game sounds: the music setting does not mute them.
                val drawing = GameState(route = AppRoute.Game, phase = GamePhase.Drawing, isPaused = false)
                music.update(state = drawing, enabled = false)
                music.countdownTick(isHigh = false)
                assertEquals(1L, music.tickStartCount)
                music.wrongGuess()
                music.countdownTick(isHigh = true)
                assertEquals(1L, music.tickStartCount)
            }
            SystemClock.sleep(BEEP_END_MS)
            compose.runOnIdle {
                music.countdownTick(isHigh = true)
                assertEquals(2L, music.tickStartCount)
                val result =
                    RoundResult(target = "cat", elapsedMilliseconds = 0, points = 0, outcome = RoundOutcome.TIMED_OUT)
                val timedOut =
                    GameState(
                        route = AppRoute.Game,
                        phase = GamePhase.TurnFailed,
                        isPaused = false,
                        roundResults = listOf(result),
                    )
                music.update(state = timedOut, enabled = false)
                assertEquals(R.raw.round_failure, music.currentCueResource)
                music.countdownTick(isHigh = true)
                assertEquals(2L, music.tickStartCount)
                music.setForeground(false)
                music.countdownTick(isHigh = true)
                assertEquals(2L, music.tickStartCount)
            }
        } finally {
            compose.runOnIdle { music.close() }
        }
    }

    @Test
    fun loopDipsUnderTheVoice() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        // Dispose the app's audio owner first, so its controller cannot take the loop over during a fade.
        compose.runOnIdle { compose.activity.setContent {} }
        compose.waitForIdle()
        // The controller belongs to the main thread, so the finally block closes it there.
        @Suppress("MissingUseCall") val music = compose.runOnIdle { GameMusicController(context) }
        try {
            val drawing = GameState(route = AppRoute.Game, phase = GamePhase.Drawing, isPaused = false)
            val full = compose.runOnIdle {
                music.update(state = drawing, enabled = true)
                checkNotNull(music.currentLoopVolume)
            }
            compose.runOnIdle { music.duckLoop(true) }
            compose.waitUntil(LOAD_TIMEOUT_MS) {
                compose.runOnIdle { checkNotNull(music.currentLoopVolume) < full / 2 }
            }
            compose.runOnIdle {
                // A loop that starts during the dip starts low.
                music.update(state = drawing.copy(phase = GamePhase.WaitingToDraw), enabled = true)
                assertEquals(R.raw.menu_music, music.currentLoopResource)
                assertTrue(checkNotNull(music.currentLoopVolume) < full / 2)
                music.duckLoop(false)
            }
            compose.waitUntil(LOAD_TIMEOUT_MS) { compose.runOnIdle { music.currentLoopVolume == full } }
        } finally {
            compose.runOnIdle { music.close() }
        }
    }

    @Test
    fun onlyGameplayLoopHurries() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        compose.runOnIdle {
            GameMusicController(context).use { music ->
                val drawing = GameState(route = AppRoute.Game, phase = GamePhase.Drawing, isPaused = false)
                music.update(state = drawing, enabled = true)
                assertEquals(1f, music.currentLoopSpeed)
                music.setRushed(true)
                assertEquals(MUSIC_RUSH_SPEED, music.currentLoopSpeed)
                music.update(state = drawing.copy(isPaused = true), enabled = true)
                assertNull(music.currentLoopResource)
                // A loop that starts again near the deadline starts hurried.
                music.update(state = drawing, enabled = true)
                assertEquals(R.raw.gameplay_music, music.currentLoopResource)
                assertEquals(MUSIC_RUSH_SPEED, music.currentLoopSpeed)
                music.setRushed(false)
                assertEquals(1f, music.currentLoopSpeed)
                music.setRushed(true)
                music.update(state = drawing.copy(phase = GamePhase.WaitingToDraw), enabled = true)
                assertEquals(R.raw.menu_music, music.currentLoopResource)
                assertEquals(1f, music.currentLoopSpeed)
                music.update(state = drawing, enabled = false)
                assertNull(music.currentLoopSpeed)
            }
        }
    }

    @Test
    fun musicSettingSurvivesRecreation() {
        compose.activity.getSharedPreferences("audio", 0).edit(commit = true) {
            putBoolean("music_enabled", false)
        }
        compose.activityRule.scenario.recreate()
        compose.openOptions()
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

    private companion object {
        const val LOAD_TIMEOUT_MS = 5_000L

        /** The wrong-guess beep lasts 140 ms. */
        const val BEEP_END_MS = 250L
    }
}
