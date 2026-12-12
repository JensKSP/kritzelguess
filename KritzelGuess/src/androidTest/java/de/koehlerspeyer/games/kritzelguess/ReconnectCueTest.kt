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
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** When a result cue that a nearby reconnect pause deferred plays, and when it is stale. */
@RunWith(AndroidJUnit4::class)
class ReconnectCueTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()
    private val success =
        RoundResult(target = "cat", elapsedMilliseconds = 3000, points = 900, outcome = RoundOutcome.RECOGNIZED)
    private val drawing =
        GameState(route = AppRoute.Game, phase = GamePhase.Drawing, isPaused = false, isNetworkGame = true)
    private val recognized = drawing.copy(phase = GamePhase.Recognized, roundResults = listOf(success))

    @Test
    fun reconnectCueSurvivesLeaving() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        compose.runOnIdle {
            GameMusicController(context).use { music ->
                music.update(
                    state = drawing,
                    enabled = true,
                    isLoopAllowed = false,
                    sharedRound = first(paused = false),
                )
                music.update(
                    state = recognized,
                    enabled = true,
                    isLoopAllowed = false,
                    sharedRound = first(paused = true),
                )
                // The player looks at Android settings while the round waits for a reconnect.
                music.setForeground(false)
                music.setForeground(true, current = recognized)
                assertEquals(0L, music.cueStartCount)
                music.update(
                    state = recognized,
                    enabled = true,
                    isLoopAllowed = false,
                    sharedRound = first(paused = false),
                )
                assertEquals(R.raw.round_success, music.currentCueResource)
            }
        }
    }

    @Test
    fun pauseEndedAwayPlaysOnReturn() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        compose.runOnIdle {
            // The reconnect pause ends while the app is visible but not resumed. The fresh update on return plays it.
            GameMusicController(context).use { music ->
                music.update(
                    state = drawing,
                    enabled = false,
                    isLoopAllowed = false,
                    sharedRound = first(paused = false),
                )
                music.update(
                    state = recognized,
                    enabled = false,
                    isLoopAllowed = false,
                    sharedRound = first(paused = true),
                )
                music.setForeground(false)
                music.update(
                    state = recognized,
                    enabled = false,
                    isLoopAllowed = false,
                    sharedRound = first(paused = false),
                )
                music.setForeground(true, current = recognized)
                assertEquals(0L, music.cueStartCount)
                music.update(
                    state = recognized,
                    enabled = false,
                    isLoopAllowed = false,
                    sharedRound = first(paused = false),
                )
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

    @Test
    fun deferredCueWaitsForFreshState() {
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
                val first =
                    MultiplayerMatchState(
                        matchId = "match",
                        settings = MultiplayerSettings(),
                        players = emptyList(),
                        phase = MultiplayerMatchPhase.DRAWING,
                        round = sharedRound(number = 1),
                    )
                music.update(state = drawing, enabled = false, isLoopAllowed = false, sharedRound = first)
                music.update(
                    state = recognized,
                    enabled = false,
                    isLoopAllowed = false,
                    sharedRound = first.copy(pausedAtMs = 1),
                )
                // The reconnect pause ends after ON_PAUSE, and the match is lost while the app is stopped.
                music.setForeground(false)
                music.update(state = recognized, enabled = false, isLoopAllowed = false, sharedRound = first)
                music.setForeground(true, current = recognized, currentDefeat = "match")
                assertEquals(0L, music.cueStartCount)
                music.update(
                    state = recognized,
                    enabled = false,
                    isLoopAllowed = false,
                    sharedRound = first,
                    isDefeated = true,
                )
                assertEquals(0L, music.cueStartCount)
            }
        }
    }

    private fun first(paused: Boolean) =
        MultiplayerMatchState(
            matchId = "match",
            settings = MultiplayerSettings(),
            players = emptyList(),
            phase = MultiplayerMatchPhase.DRAWING,
            round = sharedRound(number = 1),
            pausedAtMs = 100L.takeIf { paused },
        )

    private fun sharedRound(number: Int) =
        MultiplayerRound(
            number = number,
            targetId = "cat",
            difficulty = DrawingDifficulty.entries.first(),
            durationMs = 30_000,
            participantIds = emptyList(),
        )
}
