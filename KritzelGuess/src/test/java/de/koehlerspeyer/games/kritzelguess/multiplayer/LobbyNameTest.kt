/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.multiplayer

import org.junit.Assert.assertEquals
import org.junit.Test

class LobbyNameTest {
    private val alone = MultiplayerLobbyState(selfId = "self", role = LobbyRole.ALONE, nickname = "Jens")

    @Test
    fun ownLobbyFollowsTheNickname() {
        assertEquals("Jens", alone.lobbyName)
        assertEquals("Mia", alone.copy(nickname = "Mia").lobbyName)
        assertEquals("Jens", alone.copy(role = LobbyRole.HOST).lobbyName)
    }

    @Test
    fun guestsKeepTheJoinedLobbyName() {
        val guest = alone.copy(role = LobbyRole.GUEST, joinedLobbyName = "Mia")
        assertEquals("Mia", guest.lobbyName)
        // Back on its own, the device announces its own name again.
        assertEquals("Jens", guest.copy(role = LobbyRole.ALONE).lobbyName)
    }
}
