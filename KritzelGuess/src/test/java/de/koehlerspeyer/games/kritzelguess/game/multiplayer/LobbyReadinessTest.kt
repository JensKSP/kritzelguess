/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.game.multiplayer

import de.koehlerspeyer.games.kritzelguess.multiplayer.LobbyPlayer
import de.koehlerspeyer.games.kritzelguess.multiplayer.LobbyRole
import de.koehlerspeyer.games.kritzelguess.multiplayer.MultiplayerLobbyState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LobbyReadinessTest {
    private val host = LobbyPlayer(id = "h", name = "Host")
    private val guest = LobbyPlayer(id = "a", name = "Alex")
    private val older = LobbyPlayer(id = "b", name = "Alex (2)")
    private val lobby =
        MultiplayerLobbyState(
            selfId = host.id,
            hostId = host.id,
            role = LobbyRole.HOST,
            players = listOf(host, guest, older),
        )

    @Test
    fun kickPreservesOtherReadySeats() {
        val state =
            MultiplayerUiState(ready = setOf(guest.id, older.id))
                .guestStatus(id = older.id, isCompatible = false, isReady = true)
        assertEquals(setOf(older.id), state.incompatible)
        assertEquals(setOf(guest.id), state.ready)
        assertFalse(state.canStart(lobby))
        assertFalse(state.copy(ready = state.ready + older.id).canStart(lobby))
        val remaining = lobby.copy(players = listOf(host, guest))
        val after = state.retainLobbyMembers(remaining)
        assertTrue(after.incompatible.isEmpty())
        assertTrue(after.canStart(remaining))
        assertFalse(after.canStart(lobby))
    }

    @Test
    fun stateRequestsNeverSetReady() {
        val first = MultiplayerUiState().guestStatus(id = guest.id, isCompatible = false, isReady = null)
        val both = first.guestStatus(id = older.id, isCompatible = false, isReady = false)
        assertEquals(setOf(guest.id, older.id), both.incompatible)
        val fixed = both.guestStatus(id = guest.id, isCompatible = true, isReady = null)
        assertTrue(fixed.ready.isEmpty())
        assertEquals(setOf(older.id), fixed.incompatible)
        val ready = fixed.guestStatus(id = guest.id, isCompatible = true, isReady = true)
        assertEquals(ready, ready.guestStatus(id = guest.id, isCompatible = true, isReady = null))
        assertEquals(fixed, ready.guestStatus(id = guest.id, isCompatible = true, isReady = false))
    }

    @Test
    fun lastKickAndDisconnect() {
        val state = MultiplayerUiState(ready = setOf(guest.id), incompatible = setOf(older.id))
        val offline = lobby.copy(players = listOf(host, guest.copy(isConnected = false), older))
        val disconnected = state.retainLobbyMembers(offline)
        assertTrue(disconnected.ready.isEmpty())
        assertFalse(disconnected.canStart(offline))
        val alone = lobby.copy(role = LobbyRole.ALONE, players = listOf(host))
        assertEquals(MultiplayerUiState(), state.retainLobbyMembers(alone))
        assertFalse(state.canStart(alone))
        assertFalse(state.canStart(alone.copy(role = LobbyRole.HOST)))
        assertFalse(state.canStart(lobby.copy(role = LobbyRole.GUEST)))
    }
}
