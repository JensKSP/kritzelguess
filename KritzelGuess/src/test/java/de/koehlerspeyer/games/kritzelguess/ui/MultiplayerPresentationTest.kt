/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui

import de.koehlerspeyer.games.kritzelguess.game.GameFormat
import de.koehlerspeyer.games.kritzelguess.game.GameMode
import de.koehlerspeyer.games.kritzelguess.game.multiplayer.MultiplayerMatchPlayer
import de.koehlerspeyer.games.kritzelguess.game.multiplayer.MultiplayerMatchState
import de.koehlerspeyer.games.kritzelguess.game.multiplayer.MultiplayerSettings
import de.koehlerspeyer.games.kritzelguess.multiplayer.LobbyPlayer
import de.koehlerspeyer.games.kritzelguess.multiplayer.LobbyRole
import de.koehlerspeyer.games.kritzelguess.multiplayer.MultiplayerLobbyState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MultiplayerPresentationTest {
    private val guest = MultiplayerLobbyState(selfId = "guest", role = LobbyRole.GUEST)
    private val match =
        MultiplayerMatchState(matchId = "match", settings = MultiplayerSettings(), players = emptyList())

    @Test
    fun unfinishedGuestMustConfirm() {
        assertTrue(needsMultiplayerLeaveConfirm(guest, match))
        assertFalse(needsMultiplayerLeaveConfirm(guest, null))
        assertFalse(needsMultiplayerLeaveConfirm(guest, match.copy(isMatchFinished = true)))
        assertFalse(needsMultiplayerLeaveConfirm(guest.copy(isDefeated = true), match))
    }

    @Test
    fun hostGroupStillMustConfirm() {
        val host =
            guest.copy(
                role = LobbyRole.HOST,
                players = listOf(LobbyPlayer(id = "host", name = "Host"), LobbyPlayer(id = "guest", name = "Guest")),
            )
        assertTrue(needsMultiplayerLeaveConfirm(host, null))
        assertTrue(needsMultiplayerLeaveConfirm(host, match.copy(isMatchFinished = true)))
        assertFalse(needsMultiplayerLeaveConfirm(host.copy(players = emptyList()), null))
    }

    @Test
    fun forfeitedScoreCannotWin() {
        val players =
            listOf(
                MultiplayerMatchPlayer(id = "gone", name = "Gone", totalPoints = 9999, isForfeited = true),
                MultiplayerMatchPlayer(id = "a", name = "A", totalPoints = 100),
                MultiplayerMatchPlayer(id = "b", name = "B", totalPoints = 100),
            )
        assertEquals(listOf("a", "b"), multiplayerWinners(match.copy(players = players)).map { it.id })
        assertTrue(multiplayerWinners(match.copy(players = players.take(1))).isEmpty())
    }

    @Test
    fun committedWinSurvivesIdleLoss() {
        val winner = MultiplayerMatchPlayer(id = "winner", name = "Winner", isConnected = false, totalPoints = 100)
        assertEquals(listOf(winner), multiplayerWinners(match.copy(players = listOf(winner), isMatchFinished = true)))
    }

    @Test
    fun survivalUsesCompletedRounds() {
        val survivor = MultiplayerMatchPlayer(id = "a", name = "A", completedRounds = 3)
        val previous =
            MultiplayerMatchPlayer(id = "b", name = "B", totalPoints = 9999, completedRounds = 2, eliminatedRound = 3)
        val state =
            match.copy(
                settings = MultiplayerSettings(format = GameFormat.ALL_YOU_CAN_DRAW, mode = GameMode.EASY),
                players = listOf(survivor, previous),
            )
        assertEquals(listOf(survivor), multiplayerWinners(state))
    }
}
