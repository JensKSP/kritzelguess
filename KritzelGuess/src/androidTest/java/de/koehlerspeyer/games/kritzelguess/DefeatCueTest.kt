/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess

import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import de.koehlerspeyer.games.kritzelguess.game.GameState
import de.koehlerspeyer.games.kritzelguess.game.multiplayer.MultiplayerMatchPhase
import de.koehlerspeyer.games.kritzelguess.game.multiplayer.MultiplayerMatchState
import de.koehlerspeyer.games.kritzelguess.game.multiplayer.MultiplayerSettings
import de.koehlerspeyer.games.kritzelguess.ui.GameMusicController
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** When the connection-defeat cue plays, and that it ends with the defeat screen. */
@RunWith(AndroidJUnit4::class)
class DefeatCueTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()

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
}
