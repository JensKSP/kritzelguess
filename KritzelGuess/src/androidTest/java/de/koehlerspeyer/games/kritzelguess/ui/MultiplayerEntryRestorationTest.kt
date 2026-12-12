/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui

import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import de.koehlerspeyer.games.kritzelguess.PlayTogetherAccessRule
import de.koehlerspeyer.games.kritzelguess.data.AgeCheckDecision
import de.koehlerspeyer.games.kritzelguess.data.AgeChecker
import de.koehlerspeyer.games.kritzelguess.ui.theme.KritzelGuessTheme
import kotlinx.coroutines.CompletableDeferred
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.RuleChain

class MultiplayerEntryRestorationTest {
    private val compose = createComposeRule()
    @get:Rule val rules: RuleChain = RuleChain.outerRule(PlayTogetherAccessRule()).around(compose)
    private val restoration = StateRestorationTester(compose)
    private var session = MultiplayerEntrySession()
    private lateinit var entry: MultiplayerEntry
    private val restoredDecision = CompletableDeferred<AgeCheckDecision>()
    private var calls = 0
    private var isRestoring = false
    private var isRestoredLobbyShown = false
    private var isProfileConfirmed by mutableStateOf(true)
    private val checker = AgeChecker { _, _ ->
        calls++
        if (calls == 1) AgeCheckDecision.ALLOWED else restoredDecision.await()
    }

    @Test
    fun restoredUnderSixIsBlocked() {
        openLobby()
        restoreNewProcess()
        restoredDecision.complete(AgeCheckDecision.BELOW_MULTIPLAYER_AGE)
        compose.onNodeWithTag("age_status_underage").assertExists()
        compose.onNodeWithTag("test_lobby").assertDoesNotExist()
        compose.runOnIdle {
            assertFalse(isRestoredLobbyShown)
            assertFalse(entry.isVisible)
            assertEquals(2, calls)
        }
    }

    @Test
    fun restoredLobbyWaitsForCheck() {
        openLobby()
        restoreNewProcess()
        restoredDecision.complete(AgeCheckDecision.ALLOWED)
        compose.onNodeWithTag("test_lobby").assertIsDisplayed()
        compose.runOnIdle {
            assertTrue(isRestoredLobbyShown)
            assertEquals(2, calls)
        }
    }

    @Test
    fun restoredLobbyWaitsForProfile() {
        openLobby()
        restoreNewProcess()
        // An install from before profiles passes the check while its first-start page is still unanswered.
        compose.runOnIdle { isProfileConfirmed = false }
        restoredDecision.complete(AgeCheckDecision.ALLOWED)
        compose.waitForIdle()
        compose.onNodeWithTag("test_lobby").assertDoesNotExist()
        compose.runOnIdle { assertFalse(entry.isVisible) }
        compose.runOnIdle { isProfileConfirmed = true }
        compose.onNodeWithTag("test_lobby").assertIsDisplayed()
    }

    @Test
    fun recreationKeepsLiveSession() {
        openLobby()
        isRestoring = true
        restoration.emulateSavedInstanceStateRestore()
        compose.onNodeWithTag("test_lobby").assertIsDisplayed()
        compose.onNodeWithTag("multiplayer_access").assertDoesNotExist()
        compose.runOnIdle { assertEquals(1, calls) }
    }

    private fun openLobby() {
        restoration.setContent {
            CompositionLocalProvider(LocalAgeChecker provides checker) {
                KritzelGuessTheme {
                    entry = rememberMultiplayerEntry(isProfileConfirmed, session)
                    if (entry.isVisible) {
                        SideEffect { if (isRestoring) isRestoredLobbyShown = true }
                        Text("Lobby", Modifier.testTag("test_lobby"))
                    }
                }
            }
        }
        compose.runOnIdle { entry.request() }
        compose.onNodeWithTag("test_lobby").assertIsDisplayed()
    }

    private fun restoreNewProcess() {
        // Plain fields change only when content is recreated, after the old visibility has been saved.
        isRestoring = true
        session = MultiplayerEntrySession()
        restoration.emulateSavedInstanceStateRestore()
        compose.onNodeWithTag("age_status_checking").assertExists()
        compose.onNodeWithTag("test_lobby").assertDoesNotExist()
        compose.runOnIdle {
            assertFalse(isRestoredLobbyShown)
            assertFalse(entry.isVisible)
            assertEquals(2, calls)
        }
    }
}
