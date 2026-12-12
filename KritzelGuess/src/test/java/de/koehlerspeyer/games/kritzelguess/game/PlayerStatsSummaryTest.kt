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
import org.junit.Assert.assertTrue
import org.junit.Test

class PlayerStatsSummaryTest {
    private val soloEasy =
        playedGame(
            rounds =
                listOf(
                    playedRound(target = "apple", elapsedMs = 4_000),
                    playedRound(target = "cat", elapsedMs = 12_000),
                    playedRound(target = "sun", outcome = StatsOutcome.TIMED_OUT, elapsedMs = 60_000),
                ),
        )
    private val nearbyWin =
        playedGame(
                rounds =
                    listOf(
                        playedRound(target = "tree", difficulty = DrawingDifficulty.HARD, elapsedMs = 7_000),
                        playedRound(
                            target = "bus",
                            difficulty = DrawingDifficulty.HARD,
                            outcome = StatsOutcome.SKIPPED,
                        ),
                        playedRound(target = "hat", difficulty = DrawingDifficulty.HARD, elapsedMs = 9_000),
                    ),
            )
            .ranked()
            .copy(gameMode = GameMode.DIFFICULT, score = 3000)
    private val stats = PlayerStats().recordAll(listOf(soloEasy, nearbyWin))

    @Test
    fun combinesAllWithoutFilter() {
        val summary = stats.summary(StatsFilter())

        assertEquals(2, summary.finishedGames)
        assertEquals(6, summary.rounds)
        assertEquals(4, summary.recognized)
        assertEquals(1, summary.timedOut)
        assertEquals(1, summary.skipped)
        assertEquals(1, summary.wins)
        assertEquals(0.66, summary.successRate!!, 0.0)
        assertEquals(3000, summary.bestScore)
        assertEquals(2000, summary.averageScore)
        assertEquals(2.0, summary.recognizedPerGame!!, 0.0)
        assertNull("No All you can draw game yet", summary.bestStreak)
    }

    @Test
    fun separatesSoloFromMultiplayer() {
        val solo = stats.summary(StatsFilter(mode = ModeFilter.SOLO))
        val multiplayer = stats.summary(StatsFilter(mode = ModeFilter.MULTIPLAYER))

        assertEquals(1, solo.finishedGames)
        assertEquals(0, solo.wins)
        assertEquals(3, solo.rounds)
        assertEquals(1, multiplayer.finishedGames)
        assertEquals(1, multiplayer.wins)
        assertEquals(1, multiplayer.skipped)
    }

    @Test
    fun roundsAndGamesUseOwnDifficulty() {
        val increasing =
            playedGame(
                    rounds =
                        listOf(
                            playedRound(target = "dog", elapsedMs = 5_000),
                            playedRound(target = "owl", difficulty = DrawingDifficulty.MEDIUM, elapsedMs = 6_000),
                        ),
                )
                .copy(gameMode = GameMode.INCREASING)
        val easy = stats.record(increasing).summary(StatsFilter(difficulty = DrawingDifficulty.EASY))

        assertEquals("Only the Easy game", 1, easy.finishedGames)
        assertEquals("Easy rounds from both games", 4, easy.rounds)
        assertEquals(listOf(DrawingDifficulty.EASY), easy.times.map { it.difficulty })
    }

    @Test
    fun keepsTimesPerDifficulty() {
        val times = stats.summary(StatsFilter()).times

        assertEquals(listOf(DrawingDifficulty.EASY, DrawingDifficulty.HARD), times.map { it.difficulty })
        assertEquals(
            times(difficulty = DrawingDifficulty.EASY, fastest = 4_000, average = 8_000, slowest = 12_000),
            times[0],
        )
        assertEquals(
            times(difficulty = DrawingDifficulty.HARD, fastest = 7_000, average = 8_000, slowest = 9_000),
            times[1],
        )
    }

    @Test
    fun separatesScoresFromStreaks() {
        val streak =
            playedGame(rounds = List(4) { playedRound(target = "streak_$it") })
                .copy(format = GameFormat.ALL_YOU_CAN_DRAW, score = 4)
        val withStreak = stats.record(streak)

        val draw = withStreak.summary(StatsFilter(format = GameFormat.ALL_YOU_CAN_DRAW))
        val challenge = withStreak.summary(StatsFilter(format = GameFormat.POINTS_CHALLENGE))

        assertEquals(4, draw.bestStreak)
        assertNull(draw.bestScore)
        assertEquals(1, draw.finishedGames)
        assertEquals(2, challenge.finishedGames)
        assertNull(challenge.bestStreak)
    }

    @Test
    fun roundsSuccessRateDown() {
        val almost =
            PlayerStats()
                .record(
                    playedGame(
                        rounds =
                            List(199) { playedRound(target = "hit_$it") } + playedRound(outcome = StatsOutcome.SKIPPED),
                    ),
                )

        assertEquals(0.99, almost.summary(StatsFilter()).successRate!!, 0.0)
    }

    @Test
    fun emptyStatisticsHaveNoValues() {
        val summary = PlayerStats().summary(StatsFilter())

        assertTrue(summary.isEmpty)
        assertNull(summary.successRate)
        assertNull(summary.averageScore)
        assertNull(summary.recognizedPerGame)
        assertTrue(summary.times.isEmpty())
        assertFalse(stats.summary(StatsFilter()).isEmpty)
    }

    @Test
    fun standingsShowLevelsAndProgress() {
        val standings = stats.badgeStandings().associateBy { it.badge }

        assertEquals(Badge.entries, stats.badgeStandings().map { it.badge })
        val firstDoodle = standings.getValue(Badge.FIRST_DOODLE)
        assertTrue(firstDoodle.isEarned && firstDoodle.isNew && firstDoodle.isComplete)
        assertNull("A single step has no progress bar", firstDoodle.nextGoal)
        val easyExpert = standings.getValue(Badge.EASY_EXPERT)
        assertEquals(0, easyExpert.level)
        assertEquals(2, easyExpert.progress)
        assertEquals(10, easyExpert.nextGoal)
        assertEquals("Bronze on 4 s, silver next", 10, standings.getValue(Badge.LIGHTNING).nextGoal)
        assertEquals("A levelled badge shows its first step", 1, standings.getValue(Badge.PHOTO_FINISH).nextGoal)
        assertEquals(DrawingDifficulty.EASY.classCount, standings.getValue(Badge.EASY_COLLECTION).nextGoal)
    }

    @Test
    fun secretBadgesHideUntilEarned() {
        val comeback = stats.badgeStandings().single { it.badge == Badge.COMEBACK }
        assertTrue(comeback.isHidden)

        val earned = stats.copy(badges = stats.badges + (Badge.COMEBACK to 1))
        assertFalse(earned.badgeStandings().single { it.badge == Badge.COMEBACK }.isHidden)
    }

    @Test
    fun earnedLevelsNeverShrink() {
        val gold = PlayerStats(badges = mapOf(Badge.REGULAR to 3))
        val regular = gold.badgeStandings().single { it.badge == Badge.REGULAR }

        assertEquals(3, regular.level)
        assertTrue(regular.isComplete)
        assertNull(regular.nextGoal)
        assertFalse(regular.isNew)
    }

    private fun times(difficulty: DrawingDifficulty, fastest: Long, average: Long, slowest: Long) =
        RecognitionTimes(difficulty = difficulty, fastestMs = fastest, averageMs = average, slowestMs = slowest)
}
