/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui

import de.koehlerspeyer.games.kritzelguess.game.multiplayer.MultiplayerMatchPhase
import de.koehlerspeyer.games.kritzelguess.game.multiplayer.MultiplayerMatchState
import de.koehlerspeyer.games.kritzelguess.game.multiplayer.MultiplayerRound
import de.koehlerspeyer.games.kritzelguess.game.multiplayer.MultiplayerSettings
import de.koehlerspeyer.games.kritzelguess.ml.DrawingDifficulty
import de.koehlerspeyer.games.kritzelguess.multiplayer.LobbyRole
import de.koehlerspeyer.games.kritzelguess.multiplayer.MultiplayerLobbyState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GameMusicPolicyTest {
    private val guest = MultiplayerLobbyState(selfId = "guest", hostId = "host", role = LobbyRole.GUEST)
    private val match =
        MultiplayerMatchState(matchId = "match", settings = MultiplayerSettings(), players = emptyList())

    @Test
    fun hostOwnsSharedMusic() {
        assertFalse(isSessionMusicAllowed(guest))
        val host = guest.copy(selfId = "host", role = LobbyRole.HOST)
        assertTrue(isSessionMusicAllowed(host))
        assertFalse(isSessionMusicAllowed(guest.copy(role = LobbyRole.JOINING)))
    }

    @Test
    fun soloMenuMusicIsUnchanged() {
        assertTrue(isSessionMusicAllowed(guest.copy(role = LobbyRole.CLOSED)))
        assertTrue(isSessionMusicAllowed(guest.copy(role = LobbyRole.ALONE)))
    }

    @Test
    fun onlyExplicitDefeatMakesCue() {
        assertNull(multiplayerDefeatCueKey(match = match, isConnectionDefeat = false, sessionId = "guest"))
        assertEquals("match", multiplayerDefeatCueKey(match = match, isConnectionDefeat = true, sessionId = "guest"))
        assertEquals(
            "session:guest",
            multiplayerDefeatCueKey(match = null, isConnectionDefeat = true, sessionId = "guest"),
        )
    }

    @Test
    fun idleLossPreservesFinalOutcome() {
        val committed = match.copy(phase = MultiplayerMatchPhase.COMPLETE, isMatchFinished = true)
        assertNull(multiplayerDefeatCueKey(match = committed, isConnectionDefeat = true, sessionId = "guest"))
        val finalRound =
            MultiplayerRound(
                number = 3,
                targetId = "cat",
                difficulty = DrawingDifficulty.EASY,
                durationMs = 30_000,
                participantIds = listOf("host", "guest"),
                isFinalized = true,
            )
        val reveal = committed.copy(phase = MultiplayerMatchPhase.REVEAL, round = finalRound)
        assertNull(multiplayerDefeatCueKey(match = reveal, isConnectionDefeat = true, sessionId = "guest"))
    }
}
