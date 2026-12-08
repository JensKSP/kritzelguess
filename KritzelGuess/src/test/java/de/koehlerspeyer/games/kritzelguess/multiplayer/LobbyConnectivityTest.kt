/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.multiplayer

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LobbyConnectivityTest {
    private val self = LobbyPlayer(id = "self", name = "Self")
    private val guest = LobbyPlayer(id = "guest", name = "Guest")
    private val initial =
        MultiplayerLobbyState(
            selfId = self.id,
            role = LobbyRole.HOST,
            players = listOf(self, guest),
            isInMatch = true,
        )

    @Test
    fun removingLastPeerIsAtomic() {
        val next = initial.copy(players = listOf(self))
        val published = LobbyConnectivity.reconcile(previous = initial, next = next, peerIds = emptySet())
        assertEquals(listOf(self), published.players)
        assertTrue(published.isIsolated)
        assertEquals(setOf(guest.id), published.missingPlayerIds)
    }

    @Test
    fun staleGuestRosterCannotWin() {
        val published = LobbyConnectivity.reconcile(previous = initial, next = initial, peerIds = emptySet())
        assertTrue(published.isIsolated)
        assertEquals(setOf(guest.id), published.missingPlayerIds)
    }

    @Test
    fun recoveryClearsMissingPeer() {
        val isolated = initial.copy(isIsolated = true, missingPlayerIds = setOf(guest.id))
        val published = LobbyConnectivity.reconcile(previous = isolated, next = isolated, peerIds = setOf(guest.id))
        assertFalse(published.isIsolated)
        assertTrue(published.missingPlayerIds.isEmpty())
    }

    @Test
    fun guestsRequireTheirFixedHost() {
        val other = LobbyPlayer(id = "other", name = "Other guest")
        val next = initial.copy(role = LobbyRole.GUEST, hostId = guest.id, players = listOf(self, guest, other))
        val published = LobbyConnectivity.reconcile(previous = next, next = next, peerIds = setOf(other.id))
        assertTrue(published.isIsolated)
        assertEquals(setOf(guest.id), published.missingPlayerIds)
    }

    @Test
    fun anyConnectedGuestIsCompanion() {
        val published = LobbyConnectivity.reconcile(previous = initial, next = initial, peerIds = setOf(guest.id))
        // Network membership includes a spectator; active game eligibility belongs to the rules layer.
        assertFalse(published.isIsolated)
        assertTrue(published.missingPlayerIds.isEmpty())
    }

    @Test
    fun lobbyAloneIsNotDefeated() {
        val next = initial.copy(players = listOf(self), isInMatch = false)
        val published = LobbyConnectivity.reconcile(previous = initial, next = next, peerIds = emptySet())
        assertFalse(published.isIsolated)
        assertFalse(published.isDefeated)
    }
}
