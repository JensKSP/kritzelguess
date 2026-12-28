/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.v2.createComposeRule
import de.koehlerspeyer.games.kritzelguess.game.AppRoute
import de.koehlerspeyer.games.kritzelguess.game.GamePhase
import de.koehlerspeyer.games.kritzelguess.game.GameState
import de.koehlerspeyer.games.kritzelguess.game.GuessAttempt
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Rule
import org.junit.Test

class GameSoundEffectsTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun defeatAnnouncedOnce() {
        val restoration = StateRestorationTester(compose)
        var announcements = 0
        restoration.setContent { ConnectionDefeatEffect("match") { announcements++ } }
        compose.waitForIdle()
        assertEquals(1, announcements)
        // An Activity recreation restores the saved key and does not announce the same defeat again.
        restoration.emulateSavedInstanceStateRestore()
        compose.waitForIdle()
        assertEquals(1, announcements)
    }

    // The journey goes on at once with a drawing that the player left.
    @Test
    fun reopenedDrawingStaysQuiet() {
        var beeps = 0
        var isShown = false
        val guess = GuessAttempt(label = "dog", confidence = .4f, elapsedMilliseconds = 2_000)
        val reopened =
            GameState(
                phase = GamePhase.Drawing,
                isPaused = false,
                isPractice = true,
                guessAttempts = 1,
                guessHistory = listOf(guess),
            )
        var state by mutableStateOf(reopened)
        compose.setContent { isShown = rememberWrongGuessFlash(state, sound = { beeps++ }) }
        compose.runOnIdle {
            assertEquals(0, beeps)
            assertFalse(isShown)
            state = state.copy(guessAttempts = 2, guessHistory = state.guessHistory + guess)
        }
        compose.runOnIdle { assertEquals(1, beeps) }
    }

    @Test
    fun restoredGuessesStayQuiet() {
        var beeps = 0
        val guess = GuessAttempt(label = "dog", confidence = .4f, elapsedMilliseconds = 2_000)
        // A cold start restores the drawing paused, with the guesses made before the app closed.
        var state by
            mutableStateOf(
                GameState(
                    route = AppRoute.Game,
                    phase = GamePhase.Drawing,
                    isPaused = true,
                    guessAttempts = 1,
                    guessHistory = listOf(guess),
                ),
            )
        compose.setContent {
            CompositionLocalProvider(LocalWrongGuessSound provides { beeps++ }) { rememberWrongGuessFlash(state) }
        }
        compose.waitForIdle()
        assertEquals(0, beeps)
        compose.runOnIdle { state = state.copy(isPaused = false) }
        compose.waitForIdle()
        assertEquals(0, beeps)
        compose.runOnIdle { state = state.copy(guessAttempts = 2, guessHistory = state.guessHistory + guess) }
        compose.waitForIdle()
        assertEquals(1, beeps)
    }
}
