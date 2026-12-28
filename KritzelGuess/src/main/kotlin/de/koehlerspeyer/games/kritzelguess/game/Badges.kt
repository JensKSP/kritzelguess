/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.game

import de.koehlerspeyer.games.kritzelguess.ml.DrawingDifficulty

internal const val SPECIALIST_RECOGNITIONS = 5

private val fixedDifficultyModes = listOf(GameMode.EASY, GameMode.MEDIUM, GameMode.DIFFICULT)

private fun tiers(bronze: Int, silver: Int, gold: Int) = listOf(bronze, silver, gold)

private const val TIERS = 3

private fun once(goal: Int = 1) = listOf(goal)

// 1 once the stop is finished and 2 with all its stars.
private fun JourneyTally.levelOf(stopId: String) = listOf(finishedStops, goldenStops).count { stopId in it }

/**
 * Badges and the values that earn them. Levelled badges have bronze, silver and gold goals; one-time badges have one
 * goal. The badge of a stop on the picture journey is a one-time badge that later turns gold. A badge's level is the
 * number of goals its value reaches.
 */
internal enum class Badge(
    val goals: List<Int>,
    private val measure: (PlayerStats) -> Int,
    val isSecret: Boolean = false,
) {
    REGULAR(tiers(bronze = 10, silver = 50, gold = 250), { it.finishedGames }),
    LIGHTNING(tiers(bronze = 1, silver = 10, gold = 50), { it.eventCount(StatsEvent.LIGHTNING) }),
    PHOTO_FINISH(tiers(bronze = 1, silver = 5, gold = 25), { it.eventCount(StatsEvent.PHOTO_FINISH) }),
    PERFECTIONIST(tiers(bronze = 5, silver = 15, gold = 50), { it.soloPerfectGames }),
    ON_A_ROLL(tiers(bronze = 5, silver = 10, gold = 20), { it.bestStreak }),
    CHAMPION(tiers(bronze = 3, silver = 10, gold = 25), { it.multiplayerWins }),
    EASY_EXPERT(tiers(bronze = 10, silver = 50, gold = 200), { it.recognizedOn(DrawingDifficulty.EASY) }),
    MEDIUM_EXPERT(tiers(bronze = 10, silver = 50, gold = 200), { it.recognizedOn(DrawingDifficulty.MEDIUM) }),
    DIFFICULT_EXPERT(tiers(bronze = 10, silver = 50, gold = 200), { it.recognizedOn(DrawingDifficulty.HARD) }),
    COLLECTOR(tiers(bronze = 25, silver = 100, gold = 400), { it.collected() }),
    MISUNDERSTOOD_ARTIST(tiers(bronze = 10, silver = 50, gold = 200), { it.timedOutRounds }),
    JOURNEY_ONE_STAR(once(), { it.journey.mostStars }),
    JOURNEY_TWO_STARS(once(goal = 2), { it.journey.mostStars }),
    JOURNEY_THREE_STARS(once(goal = 3), { it.journey.mostStars }),
    JOURNEY_FARM(listOf(1, 2), { it.journey.levelOf("farm") }),
    JOURNEY_VILLAGE(listOf(1, 2), { it.journey.levelOf("village") }),
    JOURNEY_CLOTHES(listOf(1, 2), { it.journey.levelOf("clothes") }),
    JOURNEY_FOREST(listOf(1, 2), { it.journey.levelOf("forest") }),
    JOURNEY_LAKE(listOf(1, 2), { it.journey.levelOf("lake") }),
    JOURNEY_CASTLE(listOf(1, 2), { it.journey.levelOf("castle") }),
    FIRST_DOODLE(once(), { it.recognizedRounds }),
    FIRST_WIN(once(), { it.multiplayerWins }),
    FIRST_PERFECT_GAME(once(), { it.soloPerfectGames }),
    SPEED_SWEEP(once(), { it.eventCount(StatsEvent.SPEED_SWEEP) }),
    FULL_HOUSE(once(), { it.eventCount(StatsEvent.FULL_HOUSE) }),
    COMEBACK(once(), { it.eventCount(StatsEvent.COMEBACK) }, isSecret = true),
    ALL_ROUNDER(once(goal = fixedDifficultyModes.size), { it.masteredDifficulties }),
    SPECIALIST(once(goal = SPECIALIST_RECOGNITIONS), { it.mostRecognizedDrawing }),
    NEMESIS_DEFEATED(once(), { it.eventCount(StatsEvent.NEMESIS_DEFEATED) }, isSecret = true),
    EASY_COLLECTION(once(goal = DrawingDifficulty.EASY.classCount), { it.collected(DrawingDifficulty.EASY) }),
    MEDIUM_COLLECTION(once(goal = DrawingDifficulty.MEDIUM.classCount), { it.collected(DrawingDifficulty.MEDIUM) }),
    DIFFICULT_COLLECTION(once(goal = DrawingDifficulty.HARD.classCount), { it.collected(DrawingDifficulty.HARD) }),
    MASTER_COLLECTOR(once(goal = DrawingDifficulty.entries.sumOf { it.classCount }), { it.collected() });

    val isLevelled: Boolean
        get() = goals.size == TIERS

    /** The value the goals compare against, also usable as progress. */
    fun progress(stats: PlayerStats): Int = measure(stats)

    fun levelFor(stats: PlayerStats): Int {
        val value = progress(stats)
        return goals.count { value >= it }
    }
}

internal val PlayerStats.finishedGames: Int
    get() = games.values.sumOf { it.finished }

internal val PlayerStats.recognizedRounds: Int
    get() = rounds.values.sumOf { it.recognized }

internal val PlayerStats.timedOutRounds: Int
    get() = rounds.values.sumOf { it.timedOut }

internal val PlayerStats.soloPerfectGames: Int
    get() = games.filterKeys { it.mode == PlayMode.SOLO }.values.sumOf { it.perfect }

internal val PlayerStats.multiplayerWins: Int
    get() = games.filterKeys { it.mode.isMultiplayer }.values.sumOf { it.wins }

internal val PlayerStats.bestStreak: Int
    get() = games.values.maxOfOrNull { it.bestStreak } ?: 0

internal val PlayerStats.mostRecognizedDrawing: Int
    get() = drawings.values.maxOfOrNull { it.recognized } ?: 0

/** Fixed difficulties with a solo perfect game or a multiplayer win. */
internal val PlayerStats.masteredDifficulties: Int
    get() = fixedDifficultyModes.count { mode ->
        games.any { (key, tally) -> key.gameMode == mode && tally.isMastered }
    }

private val GameTally.isMastered: Boolean
    get() = perfect > 0 || wins > 0

internal fun PlayerStats.eventCount(event: StatsEvent): Int = events[event] ?: 0

internal fun PlayerStats.recognizedOn(difficulty: DrawingDifficulty): Int =
    rounds.filterKeys { it.difficulty == difficulty }.values.sumOf { it.recognized }

/** Different drawings recognized at least once, optionally from one difficulty's catalog. */
internal fun PlayerStats.collected(difficulty: DrawingDifficulty? = null): Int =
    drawings.values.count { it.recognized > 0 && (difficulty == null || it.difficulty == difficulty) }
