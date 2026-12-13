/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui

import androidx.activity.compose.setContent
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import de.koehlerspeyer.games.kritzelguess.MainActivity
import de.koehlerspeyer.games.kritzelguess.R
import de.koehlerspeyer.games.kritzelguess.game.multiplayer.MultiplayerMatchState
import de.koehlerspeyer.games.kritzelguess.game.multiplayer.MultiplayerSettings
import de.koehlerspeyer.games.kritzelguess.game.multiplayer.MultiplayerUiState
import de.koehlerspeyer.games.kritzelguess.multiplayer.LobbyRole
import de.koehlerspeyer.games.kritzelguess.multiplayer.MultiplayerLobbyState
import de.koehlerspeyer.games.kritzelguess.ui.theme.KritzelGuessTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

/** Exercises the production Back handler and dialog without starting a transport or inference worker. */
class MultiplayerLeaveUiTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()

    @Test
    fun guestBackRequiresConfirmation() {
        var departures = 0
        val guest = MultiplayerLobbyState(selfId = "guest", role = LobbyRole.GUEST)
        val match = MultiplayerMatchState(matchId = "match", settings = MultiplayerSettings(), players = emptyList())
        compose.activity.setContent {
            KritzelGuessTheme {
                val requestLeave =
                    rememberMultiplayerLeaveAction(
                        isConfirmationRequired = needsMultiplayerLeaveConfirm(guest, match),
                        isHost = false,
                    ) {
                        departures++
                    }
                TextButton(onClick = requestLeave, modifier = Modifier.testTag("visible_leave")) {
                    Text(stringResource(R.string.mp_leave))
                }
            }
        }
        compose.runOnIdle { compose.activity.onBackPressedDispatcher.onBackPressed() }
        compose.onNodeWithTag("multiplayer_leave_dialog").assertIsDisplayed()
        compose.runOnIdle { assertEquals(0, departures) }
        compose.onNodeWithTag("multiplayer_leave_cancel").performClick()
        compose.onNodeWithTag("multiplayer_leave_dialog").assertDoesNotExist()
        compose.onNodeWithTag("visible_leave").performClick()
        compose.onNodeWithTag("multiplayer_leave_dialog").assertIsDisplayed()
        compose.onNodeWithTag("multiplayer_leave_confirm").performClick()
        compose.runOnIdle { assertEquals(1, departures) }
        compose.onNodeWithTag("multiplayer_leave_dialog").assertDoesNotExist()
    }

    @Test
    fun leaveDialogCoversPausePopup() {
        val guest = MultiplayerLobbyState(selfId = "guest", role = LobbyRole.GUEST)
        val match =
            MultiplayerMatchState(
                matchId = "match",
                settings = MultiplayerSettings(),
                players = emptyList(),
                pausedAtMs = 0L,
            )
        compose.activity.setContent {
            KritzelGuessTheme {
                val confirmation = rememberSaveable { mutableStateOf(false) }
                val requestLeave =
                    rememberMultiplayerLeaveAction(
                        isConfirmationRequired = needsMultiplayerLeaveConfirm(guest, match),
                        isHost = false,
                        confirmation = confirmation,
                    ) {}
                // The same gate MultiplayerMatchScreen puts around the pause popup.
                if (!confirmation.value) {
                    MultiplayerPauseDialog(
                        ui = MultiplayerUiState(match = match),
                        lobby = guest,
                        hostNowMs = 0L,
                        actions = PauseActions(remove = {}, leave = requestLeave),
                    )
                }
            }
        }
        compose.onNodeWithTag("multiplayer_paused").assertIsDisplayed()
        compose.onNodeWithText(compose.activity.getString(R.string.mp_leave)).performClick()
        compose.onNodeWithTag("multiplayer_leave_dialog").assertIsDisplayed()
        compose.onNodeWithTag("multiplayer_paused").assertDoesNotExist()
        compose.onNodeWithTag("multiplayer_leave_cancel").performClick()
        compose.onNodeWithTag("multiplayer_leave_dialog").assertDoesNotExist()
        compose.onNodeWithTag("multiplayer_paused").assertIsDisplayed()
    }

    @Test
    fun pausePopupWaitsForLocalResume() {
        val guest = MultiplayerLobbyState(selfId = "guest", role = LobbyRole.GUEST)
        // The host has resumed, so the match is no longer paused, but this device still waits out the host's pause.
        val match = MultiplayerMatchState(matchId = "match", settings = MultiplayerSettings(), players = emptyList())
        val resuming = mutableStateOf(true)
        compose.activity.setContent {
            KritzelGuessTheme {
                MultiplayerPauseDialog(
                    ui = MultiplayerUiState(match = match),
                    lobby = guest,
                    hostNowMs = 0L,
                    actions = PauseActions(remove = {}, leave = {}),
                    isResuming = resuming.value,
                )
            }
        }
        compose.onNodeWithTag("multiplayer_paused").assertIsDisplayed()
        compose.runOnIdle { resuming.value = false }
        compose.onNodeWithTag("multiplayer_paused").assertDoesNotExist()
    }
}
