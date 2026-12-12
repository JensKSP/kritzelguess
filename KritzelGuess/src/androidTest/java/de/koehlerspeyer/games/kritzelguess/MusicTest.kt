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
import de.koehlerspeyer.games.kritzelguess.game.AppRoute
import de.koehlerspeyer.games.kritzelguess.game.GamePhase
import de.koehlerspeyer.games.kritzelguess.game.GameState
import de.koehlerspeyer.games.kritzelguess.game.RoundOutcome
import de.koehlerspeyer.games.kritzelguess.game.RoundResult
import de.koehlerspeyer.games.kritzelguess.game.multiplayer.MultiplayerMatchPhase
import de.koehlerspeyer.games.kritzelguess.game.multiplayer.MultiplayerMatchState
import de.koehlerspeyer.games.kritzelguess.game.multiplayer.MultiplayerSettings
import de.koehlerspeyer.games.kritzelguess.ui.AudioFocusOwner
import de.koehlerspeyer.games.kritzelguess.ui.GameMusicController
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
        listOf(R.raw.menu_music, R.raw.gameplay_music, R.raw.round_success, R.raw.round_failure).forEach { resource ->
            val player = MediaPlayer.create(context, resource, attributes, 0)
            assertTrue("Music resource $resource did not decode", player != null && player.duration > 0)
            player?.release()
        }
    }

    @Test
    fun guestCuesWithoutLoop() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        compose.runOnIdle {
            GameMusicController(context).use { music ->
                val drawing =
                    GameState(route = AppRoute.Game, phase = GamePhase.Drawing, isPaused = false, isNetworkGame = true)
                music.update(state = drawing, enabled = true, isLoopAllowed = true)
                assertEquals(R.raw.gameplay_music, music.currentLoopResource)
                music.update(state = drawing, enabled = true, isLoopAllowed = false)
                assertNull(music.currentLoopResource)
                val success =
                    RoundResult(
                        target = "cat",
                        elapsedMilliseconds = 3000,
                        points = 900,
                        outcome = RoundOutcome.RECOGNIZED,
                    )
                val recognized = drawing.copy(phase = GamePhase.Recognized, roundResults = listOf(success))
                music.update(state = recognized, enabled = true, isLoopAllowed = false)
                assertEquals(R.raw.round_success, music.currentCueResource)
                music.update(state = recognized, enabled = true, isLoopAllowed = false)
                assertEquals(1L, music.cueStartCount)
                val failure = success.copy(outcome = RoundOutcome.TIMED_OUT, points = 0)
                music.update(
                    state = drawing.copy(phase = GamePhase.TurnFailed, roundResults = listOf(success, failure)),
                    enabled = true,
                    isLoopAllowed = false,
                )
                assertEquals(R.raw.round_failure, music.currentCueResource)
                assertNull(music.currentLoopResource)
            }
        }
    }

    @Test
    fun hostLoopFollowsSharedRound() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        compose.runOnIdle {
            GameMusicController(context).use { music ->
                val shared =
                    MultiplayerMatchState(
                        matchId = "match",
                        settings = MultiplayerSettings(),
                        players = emptyList(),
                        phase = MultiplayerMatchPhase.DRAWING,
                    )
                val drawing =
                    GameState(route = AppRoute.Game, phase = GamePhase.Drawing, isPaused = false, isNetworkGame = true)
                music.update(state = drawing, enabled = true, sharedRound = shared)
                assertEquals(R.raw.gameplay_music, music.currentLoopResource)
                val success =
                    RoundResult(
                        target = "cat",
                        elapsedMilliseconds = 3000,
                        points = 900,
                        outcome = RoundOutcome.RECOGNIZED,
                    )
                val recognized = drawing.copy(phase = GamePhase.Recognized, roundResults = listOf(success))
                music.update(state = recognized, enabled = true, sharedRound = shared)
                assertEquals(R.raw.gameplay_music, music.currentLoopResource)
                assertEquals(R.raw.round_success, music.currentCueResource)
                music.update(state = recognized, enabled = true, sharedRound = shared)
                assertEquals(R.raw.round_success, music.currentCueResource)
                assertEquals(1L, music.cueStartCount)
                music.update(
                    state = recognized,
                    enabled = true,
                    sharedRound = shared.copy(phase = MultiplayerMatchPhase.REVEAL),
                )
                assertNull(music.currentLoopResource)
                assertEquals(R.raw.round_success, music.currentCueResource)
                assertEquals(1L, music.cueStartCount)
            }
        }
    }

    @Test
    fun pausedResultPlaysAfterResume() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        compose.runOnIdle {
            GameMusicController(context).use { music ->
                val success =
                    RoundResult(
                        target = "cat",
                        elapsedMilliseconds = 3000,
                        points = 900,
                        outcome = RoundOutcome.RECOGNIZED,
                    )
                val recognized =
                    GameState(
                        route = AppRoute.Game,
                        phase = GamePhase.Recognized,
                        isPaused = false,
                        isNetworkGame = true,
                        roundResults = listOf(success),
                    )
                val shared =
                    MultiplayerMatchState(
                        matchId = "match",
                        settings = MultiplayerSettings(),
                        players = emptyList(),
                        phase = MultiplayerMatchPhase.DRAWING,
                        pausedAtMs = 100,
                    )
                val resumed = shared.copy(pausedAtMs = null)
                val drawing = recognized.copy(phase = GamePhase.Drawing, roundResults = emptyList())
                music.update(state = drawing, enabled = true, isLoopAllowed = false, sharedRound = resumed)
                music.update(state = recognized, enabled = true, isLoopAllowed = false, sharedRound = shared)
                assertNull(music.currentCueResource)
                assertEquals(0L, music.cueStartCount)
                music.update(state = recognized, enabled = true, isLoopAllowed = false, sharedRound = resumed)
                assertEquals(R.raw.round_success, music.currentCueResource)
                assertNull(music.currentLoopResource)
                music.update(state = recognized, enabled = true, isLoopAllowed = false, sharedRound = resumed)
                assertEquals(1L, music.cueStartCount)
            }
        }
    }

    @Test
    fun mutedMusicKeepsGuestCue() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        compose.runOnIdle {
            GameMusicController(context).use { music ->
                val failure =
                    RoundResult(
                        target = "cat",
                        elapsedMilliseconds = 30_000,
                        points = 0,
                        outcome = RoundOutcome.TIMED_OUT,
                    )
                val failed =
                    GameState(
                        route = AppRoute.Game,
                        phase = GamePhase.TurnFailed,
                        isPaused = false,
                        isNetworkGame = true,
                        roundResults = listOf(failure),
                    )
                val drawing = failed.copy(phase = GamePhase.Drawing, roundResults = emptyList())
                music.update(state = drawing, enabled = false, isLoopAllowed = false)
                music.update(state = failed, enabled = false, isLoopAllowed = false)
                assertEquals(R.raw.round_failure, music.currentCueResource)
                music.update(state = failed, enabled = true, isLoopAllowed = false)
                assertEquals(1L, music.cueStartCount)
            }
        }
    }

    @Test
    fun mutedCueEndsWithItsRound() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        compose.runOnIdle {
            GameMusicController(context).use { music ->
                val success =
                    RoundResult(
                        target = "cat",
                        elapsedMilliseconds = 3000,
                        points = 900,
                        outcome = RoundOutcome.RECOGNIZED,
                    )
                val recognized =
                    GameState(
                        route = AppRoute.Game,
                        phase = GamePhase.Recognized,
                        isPaused = false,
                        roundResults = listOf(success),
                    )
                music.update(
                    state = recognized.copy(phase = GamePhase.Drawing, roundResults = emptyList()),
                    enabled = false,
                )
                music.update(state = recognized, enabled = false)
                assertEquals(R.raw.round_success, music.currentCueResource)
                music.update(state = recognized.copy(phase = GamePhase.WaitingToDraw), enabled = false)
                assertNull(music.currentCueResource)
            }
        }
    }

    @Test
    fun restoredGameStaysQuiet() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val success =
            RoundResult(target = "cat", elapsedMilliseconds = 3000, points = 900, outcome = RoundOutcome.RECOGNIZED)
        // A restored game arrives paused, after the app's first state, on a drawing or on a result screen.
        listOf(GamePhase.Drawing, GamePhase.Recognized).forEach { phase ->
            compose.runOnIdle {
                GameMusicController(context).use { music ->
                    music.update(state = GameState(isPaused = false), enabled = false)
                    val restored =
                        GameState(route = AppRoute.Game, phase = phase, isPaused = true, roundResults = listOf(success))
                    music.update(state = restored, enabled = false)
                    music.update(state = restored.copy(isPaused = false), enabled = false)
                    assertNull(music.currentCueResource)
                    assertEquals(0L, music.cueStartCount)
                }
            }
        }
    }

    @Test
    fun recreatedOwnerStaysQuiet() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        compose.runOnIdle {
            GameMusicController(context).use { music ->
                val failure =
                    RoundResult(
                        target = "cat",
                        elapsedMilliseconds = 30_000,
                        points = 0,
                        outcome = RoundOutcome.TIMED_OUT,
                    )
                // An eliminated player keeps the earlier result while watching later rounds.
                val watching =
                    GameState(
                        route = AppRoute.Game,
                        phase = GamePhase.TurnFailed,
                        isPaused = false,
                        isNetworkGame = true,
                        roundResults = listOf(failure),
                    )
                music.update(state = watching, enabled = false, isLoopAllowed = false)
                music.update(state = watching, enabled = false, isLoopAllowed = false)
                assertNull(music.currentCueResource)
                assertEquals(0L, music.cueStartCount)
            }
        }
    }

    @Test
    fun defeatCueEndsWithScreen() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        compose.runOnIdle {
            GameMusicController(context).use { music ->
                val lobby = GameState(isPaused = false)
                music.update(state = lobby, enabled = false, isDefeated = true)
                music.announceConnectionDefeat(key = "match")
                assertEquals(R.raw.round_failure, music.currentCueResource)
                // A restored abandoned match can be in its drawing phase behind the defeat screen.
                val abandoned =
                    MultiplayerMatchState(
                        matchId = "match",
                        settings = MultiplayerSettings(),
                        players = emptyList(),
                        phase = MultiplayerMatchPhase.DRAWING,
                    )
                music.update(state = lobby, enabled = true, sharedRound = abandoned, isDefeated = true)
                assertEquals(R.raw.round_failure, music.currentCueResource)
                assertNull(music.currentLoopResource)
                // Leaving the defeat screen ends the cue, also where no loop starts.
                music.update(state = lobby, enabled = false)
                assertNull(music.currentCueResource)
            }
        }
    }

    @Test
    fun backgroundDefeatStaysQuiet() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        compose.runOnIdle {
            GameMusicController(context).use { music ->
                music.update(state = GameState(isPaused = false), enabled = false)
                music.setForeground(false)
                // The connection timed out while the app was stopped.
                music.setForeground(true, currentDefeat = "match")
                music.announceConnectionDefeat(key = "match")
                assertNull(music.currentCueResource)
                music.announceConnectionDefeat(key = "next-match")
                assertEquals(R.raw.round_failure, music.currentCueResource)
            }
        }
    }

    @Test
    fun backgroundResultStaysQuiet() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        compose.runOnIdle {
            GameMusicController(context).use { music ->
                val failure =
                    RoundResult(
                        target = "cat",
                        elapsedMilliseconds = 30_000,
                        points = 0,
                        outcome = RoundOutcome.TIMED_OUT,
                    )
                val drawing =
                    GameState(route = AppRoute.Game, phase = GamePhase.Drawing, isPaused = false, isNetworkGame = true)
                music.update(state = drawing, enabled = false, isLoopAllowed = false)
                music.setForeground(false)
                // The nearby round ended while the app was stopped; the composition learns it after the return.
                val failed = drawing.copy(phase = GamePhase.TurnFailed, roundResults = listOf(failure))
                music.setForeground(true, current = failed)
                music.update(state = failed, enabled = false, isLoopAllowed = false)
                assertNull(music.currentCueResource)
                assertEquals(0L, music.cueStartCount)
            }
        }
    }

    @Test
    fun defeatCueIsPlayedOnce() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        compose.runOnIdle {
            GameMusicController(context).use { music ->
                music.announceConnectionDefeat(key = "match")
                assertEquals(R.raw.round_failure, music.currentCueResource)
                music.announceConnectionDefeat(key = "match")
                assertEquals(1L, music.cueStartCount)
                music.announceConnectionDefeat(key = "next-match")
                assertEquals(2L, music.cueStartCount)
            }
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
