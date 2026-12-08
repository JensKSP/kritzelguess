/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.game.multiplayer

import de.koehlerspeyer.games.kritzelguess.game.GameFormat
import de.koehlerspeyer.games.kritzelguess.game.GameMode
import de.koehlerspeyer.games.kritzelguess.ml.DrawingDifficulty
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class MultiplayerMatchEngineTest {
    @Test
    fun allRecognizedCommitsOnce() {
        val engine = engine()
        engine.prepareRound("cat", DrawingDifficulty.EASY)
        engine.scheduleRound(1_000)
        engine.tick(1_000)
        assertTrue(
            engine.recordResult(
                playerId = "a",
                outcome = MultiplayerOutcome.RECOGNIZED,
                elapsedMs = 3_000,
                receivedAtMs = 4_000,
            ),
        )
        assertEquals(MultiplayerMatchPhase.DRAWING, engine.state.phase)
        assertTrue(
            engine.recordResult(
                playerId = "b",
                outcome = MultiplayerOutcome.RECOGNIZED,
                elapsedMs = 5_000,
                receivedAtMs = 6_000,
            ),
        )
        assertEquals(MultiplayerMatchPhase.REVEAL, engine.state.phase)
        assertEquals(listOf(950, 917), engine.state.players.map { it.totalPoints })
        assertFalse(
            engine.recordResult(
                playerId = "a",
                outcome = MultiplayerOutcome.RECOGNIZED,
                elapsedMs = 0,
                receivedAtMs = 6_100,
            ),
        )
        engine.tick(100_000)
        assertEquals(listOf(950, 917), engine.state.players.map { it.totalPoints })
        assertEquals(5_000L, engine.state.round?.replayDurationMs)
    }

    @Test
    fun graceIsDeliveryOnly() {
        val engine = engine()
        engine.prepareRound("cat", DrawingDifficulty.HARD)
        engine.scheduleRound(1_000)
        engine.tick(31_000)
        assertEquals(MultiplayerMatchPhase.COLLECTING, engine.state.phase)
        assertFalse(
            engine.recordResult(
                playerId = "a",
                outcome = MultiplayerOutcome.RECOGNIZED,
                elapsedMs = 30_000,
                receivedAtMs = 31_001,
            ),
        )
        assertTrue(
            engine.recordResult(
                playerId = "a",
                outcome = MultiplayerOutcome.RECOGNIZED,
                elapsedMs = 29_999,
                receivedAtMs = 33_249,
            ),
        )
        assertFalse(
            engine.recordResult(
                playerId = "b",
                outcome = MultiplayerOutcome.RECOGNIZED,
                elapsedMs = 29_000,
                receivedAtMs = 33_250,
            ),
        )
        engine.tick(33_250)
        assertEquals(MultiplayerOutcome.TIMED_OUT, checkNotNull(engine.state.round).results.last().outcome)
        assertFalse(
            engine.recordResult(
                playerId = "b",
                outcome = MultiplayerOutcome.RECOGNIZED,
                elapsedMs = 20_000,
                receivedAtMs = 33_251,
            ),
        )
    }

    @Test
    fun failedAndCancelledRounds() {
        val engine = engine()
        engine.prepareRound("cat", DrawingDifficulty.HARD)
        engine.scheduleRound(1_000)
        engine.cancelRound()
        engine.prepareRound("dog", DrawingDifficulty.HARD)
        assertEquals(1, engine.state.round?.number)
        engine.scheduleRound(5_000)
        engine.tick(5_000)
        engine.recordResult(
            playerId = "a",
            outcome = MultiplayerOutcome.WRITING_DETECTED,
            elapsedMs = 1_000,
            receivedAtMs = 6_000,
        )
        engine.recordResult(
            playerId = "b",
            outcome = MultiplayerOutcome.RECOGNIZED,
            elapsedMs = 3_000,
            receivedAtMs = 8_000,
        )
        assertEquals(MultiplayerMatchPhase.DRAWING, engine.state.phase)
        engine.tick(37_250)
        assertEquals(MultiplayerMatchPhase.REVEAL, engine.state.phase)
    }

    @Test
    fun survivalAllFailTies() {
        val engine = engine(survival = true)
        engine.prepareRound("cat", DrawingDifficulty.HARD)
        engine.scheduleRound(0)
        engine.tick(32_250)
        assertTrue(engine.state.isMatchFinished)
        assertTrue(engine.state.round?.isExampleShown == true)
        assertEquals(listOf(1, 1), engine.state.standings.map { it.rank })
        assertEquals(listOf(1, 1), engine.state.players.map { it.eliminatedRound })
    }

    @Test
    fun disconnectRetainsSuccess() {
        val engine = engine(survival = true)
        engine.prepareRound("cat", DrawingDifficulty.HARD)
        engine.scheduleRound(0)
        engine.recordResult(
            playerId = "a",
            outcome = MultiplayerOutcome.RECOGNIZED,
            elapsedMs = 5_000,
            receivedAtMs = 5_000,
        )
        engine.setConnected("a", false)
        engine.setConnected("b", false)
        engine.tick(32_250)
        assertEquals(MultiplayerOutcome.RECOGNIZED, checkNotNull(engine.state.round).results.first().outcome)
        assertEquals(MultiplayerOutcome.CONNECTION_LOST, checkNotNull(engine.state.round).results.last().outcome)
        assertEquals("a", engine.state.activePlayers.single().id)
        assertEquals(1, engine.state.players.first().completedRounds)
    }

    @Test
    fun survivorWinsAfterForfeit() {
        val engine = engine(survival = true)
        engine.prepareRound("cat", DrawingDifficulty.HARD)
        engine.scheduleRound(0)
        engine.forfeit("b")
        assertEquals(MultiplayerMatchPhase.COMPLETE, engine.state.phase)
        assertTrue(engine.state.players.last().isForfeited)
        assertEquals(null, engine.state.standings.last().rank)
        assertFalse(engine.state.round?.isFinalized == true)
    }

    @Test
    fun departureShrinksCurrentQuorum() {
        val engine =
            MultiplayerMatchEngine(
                matchId = "match",
                settings = MultiplayerSettings(),
                players = players() + MultiplayerMatchPlayer(id = "c", name = "C"),
            )
        engine.prepareRound("cat", DrawingDifficulty.HARD)
        engine.scheduleRound(0)
        engine.forfeit("c")
        engine.recordResult(
            playerId = "a",
            outcome = MultiplayerOutcome.RECOGNIZED,
            elapsedMs = 5_000,
            receivedAtMs = 5_000,
        )
        engine.recordResult(
            playerId = "b",
            outcome = MultiplayerOutcome.RECOGNIZED,
            elapsedMs = 7_000,
            receivedAtMs = 7_000,
        )
        assertTrue(engine.state.round?.isFinalized == true)
        assertEquals(listOf("a", "b"), engine.state.round?.participantIds)
        assertTrue(engine.state.players.last().isForfeited)
        engine.prepareRound("dog", DrawingDifficulty.HARD)
        assertEquals(listOf("a", "b"), engine.state.round?.participantIds)
    }

    @Test
    fun survivalHistoryBounded() {
        val engine = engine(survival = true)
        repeat(105) { index ->
            val start = index * 40_000L
            engine.prepareRound("cat", DrawingDifficulty.HARD)
            engine.scheduleRound(start)
            engine.recordResult(
                playerId = "a",
                outcome = MultiplayerOutcome.RECOGNIZED,
                elapsedMs = 5_000,
                receivedAtMs = start + 5_000,
            )
            engine.recordResult(
                playerId = "b",
                outcome = MultiplayerOutcome.RECOGNIZED,
                elapsedMs = 6_000,
                receivedAtMs = start + 6_000,
            )
        }
        assertEquals(100, engine.state.history.size)
        assertEquals(105, engine.state.round?.number)
        assertEquals(listOf(105, 105), engine.state.players.map { it.completedRounds })
        assertFalse(engine.state.isMatchFinished)
    }

    @Test
    fun exactRoundCounts() {
        for (rounds in listOf(1, 12)) {
            val engine =
                MultiplayerMatchEngine(
                    matchId = "match",
                    settings = MultiplayerSettings(rounds = rounds),
                    players = players(),
                )
            repeat(rounds) { index ->
                val start = index * 40_000L
                engine.prepareRound("cat", DrawingDifficulty.HARD)
                engine.scheduleRound(start)
                engine.recordResult(
                    playerId = "a",
                    outcome = MultiplayerOutcome.RECOGNIZED,
                    elapsedMs = 5_000,
                    receivedAtMs = start + 5_000,
                )
                engine.recordResult(
                    playerId = "b",
                    outcome = MultiplayerOutcome.RECOGNIZED,
                    elapsedMs = 6_000,
                    receivedAtMs = start + 6_000,
                )
                assertEquals(index == rounds - 1, engine.state.isMatchFinished)
            }
            engine.showMatchResults()
            val completed = engine.state
            assertEquals(completed, engine.showMatchResults())
            assertThrows(IllegalStateException::class.java) { engine.prepareRound("dog", DrawingDifficulty.HARD) }
        }
    }

    @Test
    fun spectatorsDoNotDraw() {
        val engine =
            MultiplayerMatchEngine(
                matchId = "match",
                settings = MultiplayerSettings(format = GameFormat.ALL_YOU_CAN_DRAW, mode = GameMode.DIFFICULT),
                players = players() + MultiplayerMatchPlayer(id = "c", name = "C"),
            )
        engine.prepareRound("cat", DrawingDifficulty.HARD)
        engine.scheduleRound(0)
        engine.recordResult(
            playerId = "a",
            outcome = MultiplayerOutcome.RECOGNIZED,
            elapsedMs = 5_000,
            receivedAtMs = 5_000,
        )
        engine.recordResult(
            playerId = "b",
            outcome = MultiplayerOutcome.RECOGNIZED,
            elapsedMs = 6_000,
            receivedAtMs = 6_000,
        )
        engine.tick(32_250)
        assertEquals(1, engine.state.players.last().eliminatedRound)
        engine.prepareRound("dog", DrawingDifficulty.HARD)
        assertEquals(listOf("a", "b"), engine.state.round?.participantIds)
        engine.scheduleRound(40_000)
        assertFalse(
            engine.recordResult(
                playerId = "c",
                outcome = MultiplayerOutcome.RECOGNIZED,
                elapsedMs = 5_000,
                receivedAtMs = 45_000,
            ),
        )
        engine.recordResult(
            playerId = "a",
            outcome = MultiplayerOutcome.RECOGNIZED,
            elapsedMs = 5_000,
            receivedAtMs = 45_000,
        )
        engine.recordResult(
            playerId = "b",
            outcome = MultiplayerOutcome.RECOGNIZED,
            elapsedMs = 6_000,
            receivedAtMs = 46_000,
        )
        assertEquals(MultiplayerMatchPhase.REVEAL, engine.state.phase)
        assertEquals(3, engine.state.standings.last().rank)
    }

    @Test
    fun reconnectPausesActiveClock() {
        val engine = engine()
        engine.prepareRound(targetId = "cat", difficulty = DrawingDifficulty.HARD)
        engine.scheduleRound(1_000)
        engine.tick(6_000)
        engine.pause(6_000)
        val proposal = engine.state.round?.startsAtMs
        engine.tick(26_000)
        assertEquals(5_000L, engine.state.activeElapsedMs(26_000))
        engine.resume(26_000)
        assertEquals(proposal, engine.state.round?.startsAtMs)
        assertEquals(20_000L, engine.state.accumulatedPauseMs)
        engine.recordResult(
            playerId = "a",
            outcome = MultiplayerOutcome.RECOGNIZED,
            elapsedMs = 12_000,
            receivedAtMs = 33_000,
        )
        engine.recordResult(
            playerId = "b",
            outcome = MultiplayerOutcome.RECOGNIZED,
            elapsedMs = 13_000,
            receivedAtMs = 34_000,
        )
        assertEquals(MultiplayerMatchPhase.REVEAL, engine.state.phase)
    }

    @Test
    fun retryRetainsPreparationLimit() {
        val engine = engine()
        engine.prepareRound(targetId = "cat", difficulty = DrawingDifficulty.HARD, nowMs = 1_000)
        engine.pause(6_000)
        engine.resume(26_000)
        assertEquals(41_000L, engine.state.preparationDeadlineAtMs)
        engine.scheduleRound(29_500)
        engine.cancelRound()
        engine.prepareRound(targetId = "dog", difficulty = DrawingDifficulty.HARD, nowMs = 27_000)
        assertEquals(1, engine.state.round?.number)
        assertEquals(41_000L, engine.state.preparationDeadlineAtMs)
    }

    @Test
    fun pointsContinueWithOneActive() {
        val engine = engine()
        engine.prepareRound(targetId = "cat", difficulty = DrawingDifficulty.HARD)
        engine.forfeit("b")
        assertFalse(engine.state.isMatchFinished)
        assertEquals(listOf("a"), engine.state.round?.participantIds)
        engine.scheduleRound(1_000)
        engine.recordResult(
            playerId = "a",
            outcome = MultiplayerOutcome.RECOGNIZED,
            elapsedMs = 5_000,
            receivedAtMs = 6_000,
        )
        engine.prepareRound(targetId = "dog", difficulty = DrawingDifficulty.HARD)
        assertEquals(listOf("a"), engine.state.round?.participantIds)
    }

    @Test
    fun checkpointKeepsAttemptAndScore() {
        val old =
            MultiplayerMatchEngine(
                matchId = "match",
                settings = MultiplayerSettings(),
                players = players() + MultiplayerMatchPlayer(id = "c", name = "C"),
            )
        old.prepareRound(targetId = "cat", difficulty = DrawingDifficulty.HARD)
        old.scheduleRound(1_000)
        old.recordResult(
            playerId = "a",
            outcome = MultiplayerOutcome.RECOGNIZED,
            elapsedMs = 5_000,
            receivedAtMs = 6_000,
        )
        old.pause(7_000)
        val restored = MultiplayerMatchEngine.restore(checkpoint = old.state, nowMs = 27_000, hostEpoch = 1)
        restored.forfeit("c")
        restored.resume(27_000)
        assertEquals(1_000L, restored.state.round?.startsAtMs)
        assertEquals(1L, restored.state.hostEpoch)
        restored.recordResult(
            playerId = "b",
            outcome = MultiplayerOutcome.RECOGNIZED,
            elapsedMs = 12_000,
            receivedAtMs = 33_000,
        )
        assertEquals(1, restored.state.players.first().completedRounds)
        assertEquals(MultiplayerMatchPhase.REVEAL, restored.state.phase)
    }

    @Test
    fun pausedSuccessWaitsForReconnect() {
        val engine =
            MultiplayerMatchEngine(
                matchId = "match",
                settings = MultiplayerSettings(mode = GameMode.EASY, rounds = 1),
                players = players(),
            )
        engine.prepareRound(targetId = "cat", difficulty = DrawingDifficulty.EASY, nowMs = 0)
        engine.scheduleRound(1_000)
        assertTrue(
            engine.recordResult(
                playerId = "b",
                outcome = MultiplayerOutcome.RECOGNIZED,
                elapsedMs = 10_000,
                receivedAtMs = 11_000,
            ),
        )
        engine.setConnected(playerId = "b", isConnected = false)
        engine.pause(12_000)
        assertTrue(
            engine.recordResult(
                playerId = "a",
                outcome = MultiplayerOutcome.RECOGNIZED,
                elapsedMs = 10_500,
                receivedAtMs = 12_050,
            ),
        )
        engine.tick(100_000)
        assertTrue(engine.state.isPaused)
        assertFalse(engine.state.isMatchFinished)
        assertFalse(checkNotNull(engine.state.round).isFinalized)
        assertEquals(2, checkNotNull(engine.state.round).results.size)
        assertEquals(0, engine.state.players.sumOf { it.totalPoints })
        engine.setConnected(playerId = "b", isConnected = true)
        engine.resume(100_000)
        assertTrue(engine.state.isMatchFinished)
        assertTrue(checkNotNull(engine.state.round).isFinalized)
        assertEquals(MultiplayerMatchPhase.REVEAL, engine.state.phase)
        assertTrue(engine.state.players.all { it.completedRounds == 1 })
    }

    private fun engine(survival: Boolean = false) =
        MultiplayerMatchEngine(
            matchId = "match",
            settings =
                MultiplayerSettings(
                    format = if (survival) GameFormat.ALL_YOU_CAN_DRAW else GameFormat.POINTS_CHALLENGE,
                    mode = if (survival) GameMode.DIFFICULT else GameMode.INCREASING,
                ),
            players = players(),
        )

    private fun players() =
        listOf(MultiplayerMatchPlayer(id = "a", name = "A"), MultiplayerMatchPlayer(id = "b", name = "B"))
}
