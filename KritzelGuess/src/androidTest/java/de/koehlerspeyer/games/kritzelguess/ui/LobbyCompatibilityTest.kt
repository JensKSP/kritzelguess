/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui

import androidx.activity.compose.setContent
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.lifecycle.ViewModelProvider
import de.koehlerspeyer.games.kritzelguess.AppContainer
import de.koehlerspeyer.games.kritzelguess.MainActivity
import de.koehlerspeyer.games.kritzelguess.R
import de.koehlerspeyer.games.kritzelguess.game.GameViewModel
import de.koehlerspeyer.games.kritzelguess.game.multiplayer.MultiplayerAppWire
import de.koehlerspeyer.games.kritzelguess.game.multiplayer.MultiplayerLobbyConfiguration
import de.koehlerspeyer.games.kritzelguess.game.multiplayer.MultiplayerPacket
import de.koehlerspeyer.games.kritzelguess.game.multiplayer.MultiplayerPacketType
import de.koehlerspeyer.games.kritzelguess.game.multiplayer.MultiplayerViewModel
import de.koehlerspeyer.games.kritzelguess.game.multiplayer.membershipChanged
import de.koehlerspeyer.games.kritzelguess.game.multiplayer.receivePacket
import de.koehlerspeyer.games.kritzelguess.multiplayer.FoundEndpoint
import de.koehlerspeyer.games.kritzelguess.multiplayer.LobbyPlayer
import de.koehlerspeyer.games.kritzelguess.multiplayer.LobbyRole
import de.koehlerspeyer.games.kritzelguess.multiplayer.MultiplayerLobbyState
import de.koehlerspeyer.games.kritzelguess.multiplayer.PlayerSymbol
import de.koehlerspeyer.games.kritzelguess.ui.theme.KritzelGuessTheme
import java.util.UUID
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test

/** Exercise real lobby packets, roster removal and Start without opening a Nearby connection. */
class LobbyCompatibilityTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()
    private lateinit var model: MultiplayerViewModel
    private val host = LobbyPlayer(id = UUID.randomUUID().toString(), name = "Host")
    private val guest = LobbyPlayer(id = UUID.randomUUID().toString(), name = "Honor", symbol = PlayerSymbol.TREE)
    private val old = LobbyPlayer(id = UUID.randomUUID().toString(), name = "Realme", symbol = PlayerSymbol.PRETZEL)
    private val start
        get() = compose.onNodeWithTag("multiplayer_start")

    private val warning
        get() = compose.onNodeWithText(compose.activity.getString(R.string.mp_version_mismatch))

    @Before
    fun prepare() {
        compose.activity.setContent {
            val game =
                ViewModelProvider(compose.activity, AppContainer(compose.activity).viewModelFactory)[
                    GameViewModel::class.java]
            model = rememberMultiplayerController(game)
            KritzelGuessTheme {
                MultiplayerLobbyScreen(
                    lobby = model.lobby.collectAsState().value,
                    state = model.state.collectAsState().value,
                    actions =
                        MultiplayerLobbyActions(
                            join = {},
                            cancelJoin = {},
                            ready = model::ready,
                            start = model::start,
                            settings = {},
                            leave = {},
                            kick = { id ->
                                model.session.kick(id)
                                model.membershipChanged(model.lobby.value)
                            },
                        ),
                )
            }
        }
        compose.waitForIdle()
        runBlocking { model.fingerprint.await() }
    }

    @After
    fun close() {
        compose.runOnIdle {
            model.leave()
            model.session.isForeground = true
        }
    }

    @Test
    fun removeOldGuestAndStart() {
        hostLobby(listOf(host, guest, old))
        val current = runBlocking { model.fingerprint.await() }
        report(guest, current)
        report(old, "", MultiplayerPacketType.STATE_REQUEST)
        warning.assertDoesNotExist()
        report(old, "older")
        warning.assertExists()
        compose.onNodeWithText(compose.activity.getString(R.string.mp_incompatible)).assertDoesNotExist()
        start.assertIsNotEnabled()
        compose.runOnIdle {
            assertEquals(setOf(old.id), model.state.value.incompatible)
            model.start()
            assertNull(model.state.value.match)
        }
        compose.onNodeWithTag("kick_${old.id}").performScrollTo().performClick()
        report(old, "late")
        warning.assertDoesNotExist()
        start.performScrollTo().assertIsEnabled().performClick()
        compose.runOnIdle {
            val participants = checkNotNull(model.state.value.match).players.map { it.id }
            assertEquals(listOf(host.id, guest.id), participants)
        }
    }

    @Test
    fun removeLastGuestAndSearch() {
        hostLobby(listOf(host, old))
        report(old, "older", MultiplayerPacketType.STATE_REQUEST)
        warning.assertExists()
        compose.onNodeWithTag("kick_${old.id}").performScrollTo().performClick()
        warning.assertDoesNotExist()
        compose.onNodeWithTag("multiplayer_profile").assertExists()
        compose.runOnIdle {
            assertNull(model.state.value.notice)
            assertTrue(model.state.value.incompatible.isEmpty())
            assertTrue(model.lobby.value.lobbies.isEmpty())
            assertNull(model.session.found["previous"])
        }
    }

    @Test
    fun guestSeesOtherSeatWarning() {
        hostLobby(listOf(host, guest, old))
        compose.runOnIdle {
            model.session.mutableState.value = model.lobby.value.copy(role = LobbyRole.GUEST, selfId = guest.id)
            model.membershipChanged(model.lobby.value)
        }
        val conflict =
            MultiplayerPacket(
                type = MultiplayerPacketType.LOBBY_MISMATCHES,
                payload = MultiplayerAppWire.encodeMismatches(setOf(old.id)),
            )
        receive(old, conflict)
        warning.assertDoesNotExist()
        receive(host, conflict)
        warning.assertExists()
        compose.onNodeWithTag("multiplayer_ready").assertIsEnabled()
        val clear = conflict.copy(payload = MultiplayerAppWire.encodeMismatches(emptySet()))
        receive(host, clear)
        warning.assertDoesNotExist()
        val config =
            MultiplayerLobbyConfiguration(
                settings = model.state.value.settings,
                ready = emptySet(),
                fingerprint = "older",
            )
        receive(
            host,
            MultiplayerPacket(type = MultiplayerPacketType.LOBBY, payload = MultiplayerAppWire.encodeLobby(config)),
        )
        receive(host, clear)
        warning.assertExists()
        compose.onNodeWithTag("multiplayer_ready").assertIsNotEnabled()
    }

    private fun hostLobby(players: List<LobbyPlayer>) {
        compose.runOnIdle {
            val session = model.session
            session.isForeground = false
            session.found.record(
                FoundEndpoint(endpointId = "test", sessionId = "previous", name = old.name, hostId = old.id),
            )
            session.mutableState.value =
                MultiplayerLobbyState(
                    selfId = host.id,
                    nickname = host.name,
                    role = LobbyRole.HOST,
                    hostId = host.id,
                    players = players,
                    lobbies = session.found.lobbies(),
                )
            session.stopDiscovery()
            model.membershipChanged(model.lobby.value)
        }
    }

    private fun report(
        player: LobbyPlayer,
        version: String,
        type: MultiplayerPacketType = MultiplayerPacketType.READY,
    ) {
        val packet = MultiplayerPacket(type = type, value = 1, payload = version.toByteArray())
        receive(player, packet)
    }

    private fun receive(player: LobbyPlayer, packet: MultiplayerPacket) {
        compose.runOnIdle { runBlocking { model.receivePacket(player.id, MultiplayerAppWire.encode(packet)) } }
    }
}
