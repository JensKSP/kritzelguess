/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.game.multiplayer

import de.koehlerspeyer.games.kritzelguess.drawing.DrawingSnapshot
import de.koehlerspeyer.games.kritzelguess.game.GameFormat
import de.koehlerspeyer.games.kritzelguess.game.GameKey
import de.koehlerspeyer.games.kritzelguess.game.GameMode
import de.koehlerspeyer.games.kritzelguess.game.MemoryPlayerStatsStore
import de.koehlerspeyer.games.kritzelguess.game.PlayMode
import de.koehlerspeyer.games.kritzelguess.game.PlayedGame
import de.koehlerspeyer.games.kritzelguess.game.PlayerStatsRecorder
import de.koehlerspeyer.games.kritzelguess.game.RECORDED_KEY_LIMIT
import de.koehlerspeyer.games.kritzelguess.game.StatsOutcome
import de.koehlerspeyer.games.kritzelguess.game.isComeback
import de.koehlerspeyer.games.kritzelguess.game.isSpeedSweep
import de.koehlerspeyer.games.kritzelguess.game.isWin
import de.koehlerspeyer.games.kritzelguess.game.playedGame
import de.koehlerspeyer.games.kritzelguess.ml.DrawingDifficulty
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class MatchStatsObserverTest {
    private val recorded = mutableListOf<PlayedGame>()
    private val store = MemoryMatchRoundsStore()
    private val observer = MatchStatsObserver(store) { recorded += it }
    private val nearbyKey = GameKey(PlayMode.NEARBY, GameFormat.POINTS_CHALLENGE, GameMode.MEDIUM)

    @Test
    fun onlyConfirmedInkCounts() {
        val drawing =
            MatchDrawing(
                matchId = "m1",
                playerId = "me",
                number = 2,
                target = "drawing_2",
                snapshot = DrawingSnapshot(strokes = emptyList(), revision = 1, editEpoch = 0),
            )
        val confirmed = mutableListOf<Int>()
        val watch =
            MatchStatsObserver(
                store,
                onProgress = { rounds, selfId ->
                    if (drawing.isConfirmedBy(rounds, selfId)) confirmed += drawing.number
                    assertFalse(drawing.copy(matchId = "old").isConfirmedBy(rounds, selfId))
                    assertFalse(drawing.copy(target = "other").isConfirmedBy(rounds, selfId))
                    assertFalse(drawing.copy(playerId = "rival").isConfirmedBy(rounds, selfId))
                    assertFalse(drawing.copy(number = 1, target = "drawing_1").isConfirmedBy(rounds, selfId))
                },
            ) {
                recorded += it
            }
        val revealed = match(rounds = 2, phase = MultiplayerMatchPhase.REVEAL)
        val pending = revealed.history.last().copy(isFinalized = false)
        watch.observe(revealed.copy(history = listOf(revealed.history.first(), pending)), selfId = "me")
        assertTrue(confirmed.isEmpty())
        watch.observe(revealed, selfId = "me")
        watch.observe(revealed.copy(revision = 8), selfId = "me")
        assertEquals(listOf(2), confirmed)
    }

    @Test
    fun committedMatchCountsOnce() {
        val finished = match(rounds = 3, phase = MultiplayerMatchPhase.COMPLETE)

        observer.observe(match(rounds = 2, phase = MultiplayerMatchPhase.REVEAL), selfId = "me")
        observer.observe(finished, selfId = "me")
        observer.observe(finished.copy(revision = 9), selfId = "me")
        observer.observe(null, selfId = "me")

        val game = recorded.single()
        assertTrue(game.isFinished)
        assertEquals("match:m1", game.key)
        assertEquals(PlayMode.NEARBY, game.mode)
        assertEquals(GameMode.MEDIUM, game.gameMode)
        assertEquals(3, game.rounds.size)
        assertEquals(StatsOutcome.TIMED_OUT, game.rounds.first().outcome)
        assertEquals(DrawingDifficulty.MEDIUM, game.rounds.first().difficulty)
        assertEquals(45_000L, game.rounds.first().timeLimitMs)
        assertEquals(2, game.playerCount)
        assertEquals(1, game.rank)
        assertTrue(game.isWin)
        assertTrue(game.isComeback)
    }

    @Test
    fun vanishedMatchEndsEarly() {
        observer.observe(match(rounds = 1, phase = MultiplayerMatchPhase.DRAWING), selfId = "me")
        observer.observe(null, selfId = "")

        val game = recorded.single()
        assertFalse(game.isFinished)
        assertEquals(listOf(StatsOutcome.TIMED_OUT), game.rounds.map { it.outcome })
    }

    @Test
    fun strangerMatchIsIgnored() {
        observer.observe(match(rounds = 3, phase = MultiplayerMatchPhase.COMPLETE), selfId = "stranger")
        observer.observe(null, selfId = "stranger")

        assertTrue(recorded.isEmpty())
    }

    @Test
    fun forfeitCountsAsLeftEarly() {
        val match = match(rounds = 3, phase = MultiplayerMatchPhase.COMPLETE)
        val forfeited =
            match.copy(
                players = match.players.map { if (it.id == "me") it.copy(isForfeited = true) else it },
                history =
                    match.history.map { round ->
                        round.copy(
                            results =
                                round.results.map {
                                    if (it.playerId == "me") it.copy(outcome = MultiplayerOutcome.FORFEITED) else it
                                },
                        )
                    },
            )

        observer.observe(forfeited, selfId = "me")

        val game = recorded.single()

        assertTrue(game.rounds.all { it.outcome == StatsOutcome.LEFT_EARLY })
        assertNull(game.rank)
        assertFalse(game.isWin)
    }

    @Test
    fun guestKeepsEarlierRounds() {
        (1..5).forEach { rounds ->
            val phase = if (rounds == 5) MultiplayerMatchPhase.COMPLETE else MultiplayerMatchPhase.REVEAL
            val snapshot = match(rounds = rounds, phase = phase)
            observer.observe(snapshot.copy(history = snapshot.history.takeLast(3)), selfId = "me")
        }

        val game = recorded.single()
        assertEquals(
            listOf("drawing_1", "drawing_5"),
            listOf(game.rounds.first(), game.rounds.last()).map { it.targetId },
        )
        assertEquals(5, game.rounds.size)
        assertEquals(5, game.matchRounds)
        assertTrue(game.isComeback)
        assertFalse(game.isSpeedSweep)
    }

    @Test
    fun reopenedMatchKeepsRounds() {
        (1..5).forEach { observer.observe(guestSnapshot(rounds = it), selfId = "me") }
        val reopened = MatchStatsObserver(store) { recorded += it }

        reopened.observe(guestSnapshot(rounds = 5), selfId = "me")
        reopened.observe(null, selfId = null)

        val game = recorded.single()
        assertFalse(game.isFinished)
        assertEquals(5, game.rounds.size)
        assertTrue(game.isLastAfterFirstRound)
        assertNull(store.rounds)
    }

    @Test
    fun restartRecordsAbandonedMatch() {
        (1..5).forEach { observer.observe(guestSnapshot(rounds = it), selfId = "me") }
        val statsStore = MemoryPlayerStatsStore()
        val recorder = PlayerStatsRecorder(statsStore)

        recordPendingMatch(store, recorder)
        val restarted = MatchStatsObserver(store) { recorder.record(it) }
        restarted.observe(guestSnapshot(rounds = 5), selfId = "me")
        restarted.observe(null, selfId = null)

        val stats = statsStore.stats
        assertEquals(5, stats.rounds.values.sumOf { it.rounds })
        assertEquals(nearbyKey, stats.games.keys.single())
        assertEquals(1, stats.games.values.single().endedEarly)
        assertNull(store.rounds)
    }

    @Test
    fun crashAfterFinishKeepsWin() {
        val crashing = MatchStatsObserver(store) { error("The process died before saving the statistics") }
        val statsStore = MemoryPlayerStatsStore()

        assertThrows(IllegalStateException::class.java) {
            crashing.observe(match(rounds = 3, phase = MultiplayerMatchPhase.COMPLETE), selfId = "me")
        }
        recordPendingMatch(store, PlayerStatsRecorder(statsStore))

        val tally = statsStore.stats.games.getValue(nearbyKey)
        assertEquals(1, tally.finished)
        assertEquals(1, tally.wins)
        assertEquals(2_400L, tally.scoreTotal)
        assertEquals(0, tally.endedEarly)
    }

    @Test
    fun recordedMatchOutlastsKeyList() {
        (1..5).forEach { observer.observe(guestSnapshot(rounds = it), selfId = "me") }
        val statsStore = MemoryPlayerStatsStore()
        val recorder = PlayerStatsRecorder(statsStore)

        recordPendingMatch(store, recorder)
        List(RECORDED_KEY_LIMIT) { playedGame() }.forEach { recorder.record(it) }
        val restarted = MatchStatsObserver(store) { recorder.record(it) }
        restarted.observe(guestSnapshot(rounds = 5), selfId = "me")
        restarted.observe(null, selfId = null)

        assertEquals(1, statsStore.stats.games.getValue(nearbyKey).endedEarly)
        assertNull(store.rounds)
    }

    @Test
    fun unchangedSnapshotAddsNothing() {
        val snapshot = guestSnapshot(rounds = 4)
        val empty =
            MatchRounds(
                matchId = "m1",
                format = GameFormat.POINTS_CHALLENGE,
                gameMode = GameMode.MEDIUM,
                playerCount = 2,
            )
        val collected = empty.with(snapshot, "me")

        assertSame(collected, collected.with(snapshot, "me"))
        assertEquals(listOf(2, 3, 4), collected.played.keys.sorted())
    }

    @Test
    fun restoredMatchUsesCachedId() {
        val match = match(rounds = 1, phase = MultiplayerMatchPhase.DRAWING)

        assertEquals("me", match.statsPlayerId(lobbyId = "me", cachedOwnerId = "rival"))
        assertEquals("me", match.statsPlayerId(lobbyId = "new", cachedOwnerId = "me"))
        assertNull(match.statsPlayerId(lobbyId = "new", cachedOwnerId = null))
    }

    private fun guestSnapshot(rounds: Int) =
        match(rounds = rounds, phase = MultiplayerMatchPhase.REVEAL).let { it.copy(history = it.history.takeLast(3)) }

    // "me" times out in round 1, then recognizes every drawing and wins on total points.
    private fun match(rounds: Int, phase: MultiplayerMatchPhase): MultiplayerMatchState {
        val history =
            (1..rounds).map { number ->
                val isOpening = number == 1
                MultiplayerRound(
                    number = number,
                    targetId = "drawing_$number",
                    difficulty = DrawingDifficulty.MEDIUM,
                    durationMs = 45_000,
                    participantIds = listOf("me", "rival"),
                    results =
                        listOf(
                            MultiplayerRoundResult(
                                playerId = "me",
                                outcome =
                                    if (isOpening) MultiplayerOutcome.TIMED_OUT else MultiplayerOutcome.RECOGNIZED,
                                elapsedMs = if (isOpening) 45_000 else 8_000,
                                points = if (isOpening) 0 else 1_200,
                            ),
                            MultiplayerRoundResult(
                                playerId = "rival",
                                outcome = MultiplayerOutcome.RECOGNIZED,
                                elapsedMs = 20_000,
                                points = 600,
                            ),
                        ),
                    isFinalized = true,
                )
            }
        return MultiplayerMatchState(
            matchId = "m1",
            settings = MultiplayerSettings(format = GameFormat.POINTS_CHALLENGE, mode = GameMode.MEDIUM, rounds = 3),
            players =
                listOf(
                    MultiplayerMatchPlayer(id = "me", name = "Me", totalPoints = history.sumOf { it.points("me") }),
                    MultiplayerMatchPlayer(
                        id = "rival",
                        name = "Rival",
                        totalPoints = history.sumOf { it.points("rival") },
                    ),
                ),
            phase = phase,
            history = history,
            isMatchFinished = phase == MultiplayerMatchPhase.COMPLETE,
        )
    }

    private fun MultiplayerRound.points(playerId: String) = results.first { it.playerId == playerId }.points
}

private class MemoryMatchRoundsStore(var rounds: MatchRounds? = null) : MatchRoundsStore {
    override var recordedMatchId: String? = null
        private set

    override fun load(): MatchRounds? = rounds

    override fun save(rounds: MatchRounds) {
        this.rounds = rounds
    }

    override fun markRecorded(matchId: String) {
        rounds = null
        recordedMatchId = matchId
    }
}
