/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.game.multiplayer

import de.koehlerspeyer.games.kritzelguess.game.GameFormat
import de.koehlerspeyer.games.kritzelguess.game.GameMode
import de.koehlerspeyer.games.kritzelguess.ml.DrawingDifficulty
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MultiplayerConnectionQuorumTest {
    @Test
    fun spectatorNeverBlocksPhases() {
        val match = eliminatedSpectator()
        for (phase in MultiplayerMatchPhase.entries) {
            assertFalse(
                requiresMatchConnectionPause(
                    match = match.copy(phase = phase),
                    connectedIds = setOf("a", "b"),
                    coordinatorId = "a",
                    isRecovering = false,
                ),
            )
        }
    }

    @Test
    fun activeLossPausesEveryPhase() {
        val match = eliminatedSpectator()
        for (phase in MultiplayerMatchPhase.entries) {
            assertTrue(
                requiresMatchConnectionPause(
                    match = match.copy(phase = phase),
                    connectedIds = setOf("a", "c"),
                    coordinatorId = "a",
                    isRecovering = false,
                ),
            )
        }
    }

    @Test
    fun spectatorStillCountsAsPeer() {
        val match = eliminatedSpectator()
        val survivor = match.copy(players = match.players.filterNot { it.id == "b" })
        assertFalse(
            requiresMatchConnectionPause(
                match = survivor,
                connectedIds = setOf("a", "c"),
                coordinatorId = "a",
                isRecovering = false,
            ),
        )
        assertTrue(
            requiresMatchConnectionPause(
                match = survivor,
                connectedIds = setOf("a"),
                coordinatorId = "a",
                isRecovering = false,
            ),
        )
    }

    @Test
    fun forfeitedRoleNeverBlocks() {
        val match = eliminatedSpectator()
        val forfeited = match.copy(players = match.players.map { it.copy(isForfeited = it.id == "b") })
        assertFalse(
            requiresMatchConnectionPause(
                match = forfeited,
                connectedIds = setOf("a", "c"),
                coordinatorId = "a",
                isRecovering = false,
            ),
        )
    }

    @Test
    fun hostEliminationEndsForAll() {
        val engine = survivalEngine(hostId = "c")
        recognizeSurvivors(engine)
        engine.tick(33_250)
        val match = engine.state
        assertTrue(match.isMatchFinished)
        assertTrue(match.round?.isFinalized == true)
        assertTrue(match.phase == MultiplayerMatchPhase.REVEAL)
        assertTrue(match.activePlayers.map { it.id }.toSet() == setOf("a", "b"))
        assertTrue(match.players.filter { it.id != "c" }.all { it.completedRounds == 1 })
        val published = MultiplayerGameCodec.decodeState(MultiplayerGameCodec.encodeState(match))
        assertTrue(published?.isMatchFinished == true)
        engine.showMatchResults()
        assertTrue(engine.state.phase == MultiplayerMatchPhase.COMPLETE)
    }

    private fun eliminatedSpectator(): MultiplayerMatchState {
        val engine = survivalEngine(hostId = "a")
        recognizeSurvivors(engine)
        engine.tick(33_250)
        assertTrue(engine.state.players.single { it.id == "c" }.eliminatedRound != null)
        assertFalse(engine.state.isMatchFinished)
        return engine.state
    }

    private fun survivalEngine(hostId: String) =
        MultiplayerMatchEngine(
            matchId = "match",
            settings = MultiplayerSettings(format = GameFormat.ALL_YOU_CAN_DRAW, mode = GameMode.DIFFICULT),
            players = listOf("a", "b", "c").map { MultiplayerMatchPlayer(id = it, name = it) },
            hostPlayerId = hostId,
        )

    private fun recognizeSurvivors(engine: MultiplayerMatchEngine) {
        engine.prepareRound(targetId = "cat", difficulty = DrawingDifficulty.HARD)
        engine.scheduleRound(1_000)
        for (id in listOf("a", "b")) {
            engine.recordResult(
                playerId = id,
                outcome = MultiplayerOutcome.RECOGNIZED,
                elapsedMs = 5_000,
                receivedAtMs = 6_000,
            )
        }
    }
}
