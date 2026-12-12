/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess

import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import de.koehlerspeyer.games.kritzelguess.game.AppRoute
import de.koehlerspeyer.games.kritzelguess.game.GamePhase
import de.koehlerspeyer.games.kritzelguess.game.GameState
import de.koehlerspeyer.games.kritzelguess.game.RoundOutcome
import de.koehlerspeyer.games.kritzelguess.game.RoundResult
import de.koehlerspeyer.games.kritzelguess.game.multiplayer.MultiplayerMatchPhase
import de.koehlerspeyer.games.kritzelguess.game.multiplayer.MultiplayerMatchState
import de.koehlerspeyer.games.kritzelguess.game.multiplayer.MultiplayerRound
import de.koehlerspeyer.games.kritzelguess.game.multiplayer.MultiplayerSettings
import de.koehlerspeyer.games.kritzelguess.ml.DrawingDifficulty
import de.koehlerspeyer.games.kritzelguess.ui.GameMusicController
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** When round-result and connection-defeat cues play, and when an existing result stays quiet. */
@RunWith(AndroidJUnit4::class)
class ResultCueTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()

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
                        GameState(
                            route = AppRoute.Game,
                            phase = phase,
                            isPaused = true,
                            sessionId = 1,
                            roundResults = listOf(success),
                        )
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
                        pausedAtMs = 100,
                    )
                music.update(state = lobby, enabled = true, sharedRound = abandoned, isDefeated = true)
                music.update(state = lobby.copy(isPaused = true), enabled = true, isDefeated = true)
                music.update(
                    state = lobby,
                    enabled = true,
                    sharedRound = abandoned.copy(pausedAtMs = null),
                    isDefeated = true,
                )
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
            // A controller recreated in the foreground binds first and skips the defeat from before it.
            GameMusicController(context).use { music ->
                music.setForeground(true, currentDefeat = "match")
                music.setForeground(true, currentDefeat = "match")
                music.announceConnectionDefeat(key = "match")
                assertNull(music.currentCueResource)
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
    fun reconnectCueSurvivesLeaving() {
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
                val drawing =
                    GameState(route = AppRoute.Game, phase = GamePhase.Drawing, isPaused = false, isNetworkGame = true)
                val recognized = drawing.copy(phase = GamePhase.Recognized, roundResults = listOf(success))
                val paused =
                    MultiplayerMatchState(
                        matchId = "match",
                        settings = MultiplayerSettings(),
                        players = emptyList(),
                        phase = MultiplayerMatchPhase.DRAWING,
                        round = sharedRound(number = 1),
                        pausedAtMs = 100,
                    )
                val resumed = paused.copy(pausedAtMs = null)
                music.update(state = drawing, enabled = true, isLoopAllowed = false, sharedRound = resumed)
                music.update(state = recognized, enabled = true, isLoopAllowed = false, sharedRound = paused)
                // The player looks at Android settings while the round waits for a reconnect.
                music.setForeground(false)
                music.setForeground(true, current = recognized)
                assertEquals(0L, music.cueStartCount)
                music.update(state = recognized, enabled = true, isLoopAllowed = false, sharedRound = resumed)
                assertEquals(R.raw.round_success, music.currentCueResource)
            }
        }
    }

    @Test
    fun staleReconnectCueStaysQuiet() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        compose.runOnIdle {
            // Once the others have moved on to the next round, the deferred cue is stale.
            GameMusicController(context).use { music ->
                val drawing =
                    GameState(route = AppRoute.Game, phase = GamePhase.Drawing, isPaused = false, isNetworkGame = true)
                val failure =
                    RoundResult(
                        target = "cat",
                        elapsedMilliseconds = 30_000,
                        points = 0,
                        outcome = RoundOutcome.TIMED_OUT,
                    )
                val failed = drawing.copy(phase = GamePhase.TurnFailed, roundResults = listOf(failure))
                val first =
                    MultiplayerMatchState(
                        matchId = "match",
                        settings = MultiplayerSettings(),
                        players = emptyList(),
                        phase = MultiplayerMatchPhase.DRAWING,
                        round = sharedRound(number = 1),
                    )
                music.update(state = drawing, enabled = true, isLoopAllowed = false, sharedRound = first)
                music.update(
                    state = failed,
                    enabled = true,
                    isLoopAllowed = false,
                    sharedRound = first.copy(pausedAtMs = 1),
                )
                music.setForeground(false)
                music.setForeground(true, current = failed)
                val next = first.copy(round = sharedRound(number = 2))
                music.update(state = failed, enabled = true, isLoopAllowed = false, sharedRound = next)
                assertEquals(0L, music.cueStartCount)
            }
        }
    }

    private fun sharedRound(number: Int) =
        MultiplayerRound(
            number = number,
            targetId = "cat",
            difficulty = DrawingDifficulty.entries.first(),
            durationMs = 30_000,
            participantIds = emptyList(),
        )

    @Test
    fun pausedTimeoutPlaysOnResume() {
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
                val drawing = GameState(route = AppRoute.Game, phase = GamePhase.Drawing, isPaused = false)
                music.update(state = drawing, enabled = true)
                // The deadline passes as the end-game menu opens, so the pause itself records the timeout.
                val timedOut =
                    drawing.copy(phase = GamePhase.TurnFailed, isPaused = true, roundResults = listOf(failure))
                music.update(state = timedOut, enabled = true)
                assertNull(music.currentCueResource)
                music.update(state = timedOut.copy(isPaused = false), enabled = true)
                assertEquals(R.raw.round_failure, music.currentCueResource)
            }
        }
    }
}
