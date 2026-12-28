/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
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

class BadgesTest {
    @Test
    fun matchesAgreedBadgeList() {
        assertEquals(33, Badge.entries.size)
        assertEquals(11, Badge.entries.count { it.isLevelled })
        assertEquals(61, Badge.entries.sumOf { it.goals.size })
        assertEquals(setOf(Badge.COMEBACK, Badge.NEMESIS_DEFEATED), Badge.entries.filter { it.isSecret }.toSet())
        assertTrue(Badge.entries.all { it.goals == it.goals.sorted() && it.goals.distinct() == it.goals })
    }

    @Test
    fun journeyEarnsStarsAndStops() {
        val two = PlayerStats().record(JourneyTally(mostStars = 2))
        assertEquals(mapOf(Badge.JOURNEY_ONE_STAR to 1, Badge.JOURNEY_TWO_STARS to 1), two.badges)
        assertEquals(listOf(Badge.JOURNEY_ONE_STAR, Badge.JOURNEY_TWO_STARS), two.unseen.map { it.badge })
        val farm = two.record(JourneyTally(mostStars = 1, finishedStops = setOf("farm")))
        assertEquals(1, farm.badges[Badge.JOURNEY_FARM])
        val golden = JourneyTally(mostStars = 3, finishedStops = setOf("farm"), goldenStops = setOf("farm"))
        val shown = farm.seen(farm.unseen).record(golden)
        val expected = listOf(BadgeLevel(Badge.JOURNEY_THREE_STARS, 1), BadgeLevel(Badge.JOURNEY_FARM, 2))
        assertEquals(expected, shown.unseen)
        assertFalse(Badge.JOURNEY_FARM.isLevelled)
        // A journey that starts over takes nothing away.
        assertEquals(shown, shown.record(JourneyTally()))
    }

    @Test
    fun firstDrawingEarnsFirstDoodle() {
        val stats = PlayerStats().record(playedGame(listOf(playedRound()), isFinished = false))

        assertEquals(1, stats.badges[Badge.FIRST_DOODLE])
        assertEquals(listOf(BadgeLevel(Badge.FIRST_DOODLE, 1)), stats.unseen)
    }

    @Test
    fun lightningBeforeSecondCheck() {
        DrawingDifficulty.entries.forEach { difficulty ->
            val limit = difficulty.defaultFirstGuessDelayMs + difficulty.defaultGuessIntervalMs
            assertTrue(playedRound(difficulty = difficulty, elapsedMs = limit - 1).isLightning)
            assertFalse(playedRound(difficulty = difficulty, elapsedMs = limit).isLightning)
            val skipped = playedRound(difficulty = difficulty, outcome = StatsOutcome.SKIPPED, elapsedMs = 1_000)
            assertFalse(skipped.isLightning)
        }
    }

    @Test
    fun photoFinishThreeSecondsLeft() {
        assertTrue(playedRound(elapsedMs = 57_000, timeLimitMs = 60_000).isPhotoFinish)
        assertFalse(playedRound(elapsedMs = 56_999, timeLimitMs = 60_000).isPhotoFinish)
        assertTrue(playedRound(elapsedMs = 118_000, timeLimitMs = 120_000).isPhotoFinish)
        assertFalse(playedRound(outcome = StatsOutcome.TIMED_OUT, elapsedMs = 60_000).isPhotoFinish)
    }

    @Test
    fun raisedLevelReplacesUnseen() {
        val fast = { playedGame(listOf(playedRound(elapsedMs = 3_000)), isFinished = false) }

        val bronze = PlayerStats().record(fast())
        val silver = bronze.recordAll(List(9) { fast() })

        assertEquals(1, bronze.badges[Badge.LIGHTNING])
        assertEquals(2, silver.badges[Badge.LIGHTNING])
        // Bronze was never shown, so the hat shows no Lightning pin before silver.
        val unseenSilver = BadgeLevel(badge = Badge.LIGHTNING, level = 2, previous = 0)
        assertEquals(listOf(unseenSilver), silver.unseen.filter { it.badge == Badge.LIGHTNING })
    }

    @Test
    fun skippedLevelsKeepTheShownOne() {
        val fast = { playedGame(listOf(playedRound(elapsedMs = 3_000)), isFinished = false) }
        val bronze = PlayerStats().record(fast()).let { it.seen(it.unseen) }

        val gold = bronze.recordAll(List(49) { fast() })

        assertEquals(3, gold.badges[Badge.LIGHTNING])
        // Straight from the bronze pin the ceremony showed to gold.
        val unseenGold = BadgeLevel(badge = Badge.LIGHTNING, level = 3, previous = 1)
        assertEquals(listOf(unseenGold), gold.unseen.filter { it.badge == Badge.LIGHTNING })
    }

    @Test
    fun levelledBadgesFollowGoals() {
        val stats = PlayerStats().recordAll(List(10) { playedGame() })

        assertEquals(1, stats.badges[Badge.REGULAR])
        assertEquals(10, Badge.PERFECTIONIST.progress(stats))
        assertEquals(1, stats.badges[Badge.PERFECTIONIST])
        assertEquals(1, stats.badges[Badge.FIRST_PERFECT_GAME])
        assertEquals(30, Badge.EASY_EXPERT.progress(stats))
        assertEquals(1, stats.badges[Badge.EASY_EXPERT])
        assertEquals(3, Badge.COLLECTOR.progress(stats))
        assertNull(stats.badges[Badge.COLLECTOR])
    }

    @Test
    fun misunderstoodCountsTimeouts() {
        val misses =
            StatsOutcome.entries.filter { it != StatsOutcome.RECOGNIZED }.map { playedRound(outcome = it) } +
                List(9) { playedRound(outcome = StatsOutcome.TIMED_OUT) }

        val stats = PlayerStats().record(playedGame(misses, isFinished = false))

        assertEquals(10, Badge.MISUNDERSTOOD_ARTIST.progress(stats))
        assertEquals(1, stats.badges[Badge.MISUNDERSTOOD_ARTIST])
    }

    @Test
    fun fastComebackWinEarnsBadges() {
        val rounds = List(3) { playedRound(target = "drawing_$it", elapsedMs = SPEED_SWEEP_MS) }
        val game =
            playedGame(rounds)
                .ranked(playerCount = FULL_HOUSE_PLAYERS, mode = PlayMode.PASS_AND_PLAY)
                .copy(isLastAfterFirstRound = true)

        val stats = PlayerStats().record(game)

        val earned = stats.unseen.map { it.badge }.toSet()
        assertTrue(earned.containsAll(setOf(Badge.FIRST_WIN, Badge.SPEED_SWEEP, Badge.FULL_HOUSE, Badge.COMEBACK)))
        assertFalse(Badge.FIRST_PERFECT_GAME in earned)
        assertEquals(1, stats.multiplayerWins)
    }

    @Test
    fun comebackNeedsPointsChallenge() {
        val rounds = List(3) { playedRound(target = "drawing_$it", elapsedMs = 4_000) }
        val game = playedGame(rounds).ranked().copy(format = GameFormat.ALL_YOU_CAN_DRAW, isLastAfterFirstRound = true)

        val stats = PlayerStats().record(game)

        assertEquals(1, stats.badges[Badge.FIRST_WIN])
        assertEquals(0, stats.eventCount(StatsEvent.COMEBACK))
        assertEquals(0, stats.eventCount(StatsEvent.SPEED_SWEEP))
    }

    @Test
    fun nemesisNeedsThreeMisses() {
        val miss = playedRound(target = "anvil", outcome = StatsOutcome.TIMED_OUT)
        val hit = playedRound(target = "anvil")

        val twoMisses = PlayerStats().record(playedGame(listOf(miss, miss, hit), isFinished = false))
        val threeMisses = PlayerStats().record(playedGame(listOf(miss, miss, miss, hit), isFinished = false))

        assertNull(twoMisses.badges[Badge.NEMESIS_DEFEATED])
        assertEquals(1, threeMisses.badges[Badge.NEMESIS_DEFEATED])
    }

    @Test
    fun specialistNeedsFiveHits() {
        val apples = List(SPECIALIST_RECOGNITIONS) { playedRound(target = "apple") }

        val fourTimes = PlayerStats().record(playedGame(apples.drop(1), isFinished = false))
        val fiveTimes = PlayerStats().record(playedGame(apples, isFinished = false))

        assertNull(fourTimes.badges[Badge.SPECIALIST])
        assertEquals(1, fiveTimes.badges[Badge.SPECIALIST])
    }

    @Test
    fun allRounderNeedsEachDifficulty() {
        val easy = playedGame()
        val medium = playedGame().ranked().copy(gameMode = GameMode.MEDIUM)
        val increasing = playedGame().copy(gameMode = GameMode.INCREASING)
        val difficult = playedGame().copy(gameMode = GameMode.DIFFICULT)

        val twoOfThree = PlayerStats().recordAll(listOf(easy, medium, increasing))

        assertEquals(2, Badge.ALL_ROUNDER.progress(twoOfThree))
        assertNull(twoOfThree.badges[Badge.ALL_ROUNDER])
        assertEquals(1, twoOfThree.record(difficult).badges[Badge.ALL_ROUNDER])
    }

    @Test
    fun collectionsNeedWholeCatalog() {
        val easyIds = List(DrawingDifficulty.EASY.classCount) { "easy_$it" }
        val nearlyAll = easyIds.drop(1).map { playedRound(target = it) }

        val missingOne = PlayerStats().record(playedGame(nearlyAll, isFinished = false))
        val complete = missingOne.record(playedGame(listOf(playedRound(target = easyIds.first()))))

        assertNull(missingOne.badges[Badge.EASY_COLLECTION])
        assertEquals(1, complete.badges[Badge.EASY_COLLECTION])
        assertEquals(2, complete.badges[Badge.COLLECTOR])
        assertNull(complete.badges[Badge.MASTER_COLLECTOR])
        assertEquals(950, Badge.MASTER_COLLECTOR.goals.single())
    }

    @Test
    fun levelsNeverDecrease() {
        val stats = PlayerStats(badges = mapOf(Badge.CHAMPION to 3)).record(playedGame())

        assertEquals(3, stats.badges[Badge.CHAMPION])
        assertFalse(stats.unseen.any { it.badge == Badge.CHAMPION })
    }
}
