/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.game

import de.koehlerspeyer.games.kritzelguess.ml.DrawingDifficulty
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class PlayerStatsTest {
    @Test
    fun roundsCountPerDifficulty() {
        val rounds =
            listOf(
                playedRound(target = "sun", elapsedMs = 12_000),
                playedRound(target = "cat", elapsedMs = 6_000),
                playedRound(target = "owl", difficulty = DrawingDifficulty.MEDIUM, outcome = StatsOutcome.TIMED_OUT),
                playedRound(target = "fox", difficulty = DrawingDifficulty.HARD, outcome = StatsOutcome.SKIPPED),
            )

        val stats = PlayerStats().record(playedGame(rounds).copy(gameMode = GameMode.INCREASING))

        val easy =
            RoundTally(
                rounds = 2,
                recognized = 2,
                recognitionTotalMs = 18_000,
                fastestMs = 6_000,
                slowestMs = 12_000,
            )
        assertEquals(easy, stats.rounds.getValue(soloKey(DrawingDifficulty.EASY)))
        assertEquals(RoundTally(rounds = 1, timedOut = 1), stats.rounds.getValue(soloKey(DrawingDifficulty.MEDIUM)))
        assertEquals(RoundTally(rounds = 1, skipped = 1), stats.rounds.getValue(soloKey(DrawingDifficulty.HARD)))
        assertEquals(setOf(GameKey(PlayMode.SOLO, GameFormat.POINTS_CHALLENGE, GameMode.INCREASING)), stats.games.keys)
    }

    @Test
    fun missesHaveOwnCounts() {
        val misses = StatsOutcome.entries.filter { it != StatsOutcome.RECOGNIZED }.map { playedRound(outcome = it) }

        val tally = PlayerStats().record(playedGame(misses).ranked()).rounds.values.single()

        assertEquals(RoundTally(rounds = 4, timedOut = 1, skipped = 1, writingDetected = 1, leftEarly = 1), tally)
    }

    @Test
    fun gameCountsOnceByKey() {
        val game = playedGame()
        val once = PlayerStats().record(game)

        assertSame(once, once.record(game))
        assertEquals(listOf(game.key), once.recordedKeys)
    }

    @Test
    fun gameWithoutRoundsIsIgnored() {
        val empty = PlayerStats()

        assertSame(empty, empty.record(playedGame(rounds = emptyList(), isFinished = false)))
    }

    @Test
    fun keepsNewestRecordedKeys() {
        val games = List(RECORDED_KEY_LIMIT + 3) { playedGame() }

        val stats = PlayerStats().recordAll(games)

        assertEquals(games.takeLast(RECORDED_KEY_LIMIT).map { it.key }, stats.recordedKeys)
    }

    @Test
    fun endedEarlyCountsOnlyRounds() {
        val stats = PlayerStats().record(playedGame(listOf(playedRound()), isFinished = false))

        assertEquals(GameTally(endedEarly = 1), stats.games.values.single())
        assertEquals(1, stats.rounds.values.single().recognized)
        assertEquals(0, stats.finishedGames)
    }

    @Test
    fun pointsGamesKeepScores() {
        val stats = PlayerStats().recordAll(listOf(1200, 400, 2600).map { playedGame().copy(score = it) })

        val tally = stats.games.values.single()
        assertEquals(3, tally.finished)
        assertEquals(4200L, tally.scoreTotal)
        assertEquals(2600, tally.bestScore)
        assertEquals(400, tally.worstScore)
        assertEquals(9, tally.recognized)
        assertEquals(3, tally.perfect)
    }

    @Test
    fun streakGamesKeepStreaks() {
        val streak = { length: Int ->
            val hits = List(length) { playedRound(target = "drawing_$it") }
            playedGame(hits + playedRound(outcome = StatsOutcome.TIMED_OUT)).copy(format = GameFormat.ALL_YOU_CAN_DRAW)
        }

        val tally = PlayerStats().recordAll(listOf(streak(4), streak(7))).games.values.single()

        assertEquals(7, tally.bestStreak)
        assertEquals(11, tally.streakTotal)
        assertNull(tally.bestScore)
        assertEquals(0, tally.perfect)
    }

    @Test
    fun drawingsKeepCountsAndTime() {
        val rounds =
            listOf(
                playedRound(target = "kite", elapsedMs = 15_000),
                playedRound(target = "kite", outcome = StatsOutcome.TIMED_OUT, elapsedMs = 60_000),
                playedRound(target = "kite", elapsedMs = 7_000),
            )

        val kite = PlayerStats().record(playedGame(rounds)).drawings.getValue("kite")

        assertEquals(
            DrawingTally(difficulty = DrawingDifficulty.EASY, drawn = 3, recognized = 2, fastestMs = 7_000),
            kite,
        )
    }

    @Test
    fun winsNeedFirstPlaceAndRounds() {
        val win = playedGame().ranked()

        assertTrue(win.isWin)
        assertFalse(win.copy(rank = 2).isWin)
        assertFalse(win.copy(rank = null).isWin)
        assertFalse(win.copy(isFinished = false).isWin)
        assertFalse(win.copy(matchRounds = 2).isWin)
        assertFalse(win.copy(mode = PlayMode.SOLO).isWin)
        assertFalse(win.copy(playerCount = 1).isWin)
    }

    @Test
    fun perfectNeedsSoloPointsGame() {
        val perfect = playedGame()

        assertTrue(perfect.isPerfect)
        assertFalse(perfect.copy(mode = PlayMode.PASS_AND_PLAY).isPerfect)
        assertFalse(perfect.copy(format = GameFormat.ALL_YOU_CAN_DRAW).isPerfect)
        assertFalse(perfect.copy(isFinished = false).isPerfect)
        assertFalse(perfect.copy(rounds = perfect.rounds + playedRound(outcome = StatsOutcome.SKIPPED)).isPerfect)
    }

    private fun soloKey(difficulty: DrawingDifficulty) =
        RoundKey(mode = PlayMode.SOLO, format = GameFormat.POINTS_CHALLENGE, difficulty = difficulty)
}
