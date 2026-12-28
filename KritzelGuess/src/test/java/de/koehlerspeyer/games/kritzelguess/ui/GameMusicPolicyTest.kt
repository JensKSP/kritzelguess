/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui

import de.koehlerspeyer.games.kritzelguess.game.AppRoute
import de.koehlerspeyer.games.kritzelguess.game.GamePhase
import de.koehlerspeyer.games.kritzelguess.game.GameState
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

    @Test
    fun journeySoundsLikeHome() {
        // Opening the journey changes only the route.
        val home = GameState(isPaused = false)
        val journey = home.copy(route = AppRoute.Journey)
        listOf(home, journey).forEach { state ->
            assertEquals(GameMusicTrack.MENU, gameMusicTrack(state = state, isLoopAllowed = true, sharedRound = null))
            assertNull(gameMusicTrack(state = state, isLoopAllowed = false, sharedRound = null))
            assertNull(gameMusicTrack(state = state.copy(isPaused = true), isLoopAllowed = true, sharedRound = null))
        }
    }

    @Test
    fun sharedRoundOutlivesOwnGuess() {
        val recognized =
            GameState(route = AppRoute.Game, phase = GamePhase.Recognized, isPaused = false, isNetworkGame = true)
        val shared = match.copy(phase = MultiplayerMatchPhase.DRAWING)
        assertEquals(
            GameMusicTrack.GAMEPLAY,
            gameMusicTrack(state = recognized, isLoopAllowed = true, sharedRound = shared),
        )
        assertNull(
            gameMusicTrack(
                state = recognized,
                isLoopAllowed = true,
                sharedRound = shared.copy(phase = MultiplayerMatchPhase.REVEAL),
            ),
        )
        assertNull(gameMusicTrack(state = recognized, isLoopAllowed = true, sharedRound = null))
    }

    @Test
    fun sharedPauseAndGuestsMuteLoop() {
        val drawing =
            GameState(route = AppRoute.Game, phase = GamePhase.Drawing, isPaused = false, isNetworkGame = true)
        val shared = match.copy(phase = MultiplayerMatchPhase.DRAWING)
        assertNull(gameMusicTrack(state = drawing, isLoopAllowed = false, sharedRound = shared))
        assertNull(gameMusicTrack(state = drawing, isLoopAllowed = true, sharedRound = shared.copy(pausedAtMs = 100)))
        assertNull(
            gameMusicTrack(
                state = drawing,
                isLoopAllowed = true,
                sharedRound = shared.copy(phase = MultiplayerMatchPhase.COLLECTING),
            ),
        )
        assertEquals(GameMusicTrack.GAMEPLAY, gameMusicTrack(state = drawing, isLoopAllowed = true, sharedRound = null))
    }
}
