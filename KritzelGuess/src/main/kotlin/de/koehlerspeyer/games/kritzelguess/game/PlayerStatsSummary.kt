/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.game

import de.koehlerspeyer.games.kritzelguess.ml.DrawingDifficulty

/** Whose games the profile statistics combine. Multiplayer joins pass-and-play and nearby play. */
internal enum class ModeFilter(val modes: Set<PlayMode>) {
    ALL(PlayMode.entries.toSet()),
    SOLO(setOf(PlayMode.SOLO)),
    MULTIPLAYER(setOf(PlayMode.PASS_AND_PLAY, PlayMode.NEARBY)),
}

/**
 * A choice of statistics; a null format or difficulty means all of them. Rounds count under the difficulty they were
 * drawn on, games under the difficulty chosen for the whole game, so Increasing and Random games count only under all
 * difficulties while their rounds count under each round's own.
 */
internal data class StatsFilter(
    val mode: ModeFilter = ModeFilter.ALL,
    val format: GameFormat? = null,
    val difficulty: DrawingDifficulty? = null,
)

/** Every combination of filters the statistics offer, starting with no filter. */
internal val EVERY_STATS_FILTER: List<StatsFilter> =
    ModeFilter.entries.flatMap { mode ->
        (listOf(null) + GameFormat.entries).flatMap { format ->
            (listOf(null) + DrawingDifficulty.entries).map { difficulty -> StatsFilter(mode, format, difficulty) }
        }
    }

/** Recognition times on one difficulty. Round limits differ by difficulty, so times are never combined across them. */
internal data class RecognitionTimes(
    val difficulty: DrawingDifficulty,
    val fastestMs: Long,
    val averageMs: Long,
    val slowestMs: Long,
)

/** Player 1's statistics for one [StatsFilter]; a null value has no game to come from yet. */
internal data class StatsSummary(
    val finishedGames: Int = 0,
    val endedEarly: Int = 0,
    val wins: Int = 0,
    val perfectGames: Int = 0,
    val rounds: Int = 0,
    val recognized: Int = 0,
    val timedOut: Int = 0,
    val skipped: Int = 0,
    val writingDetected: Int = 0,
    val leftEarly: Int = 0,
    val bestScore: Int? = null,
    val averageScore: Int? = null,
    val bestStreak: Int? = null,
    /** Drawings recognized per finished game. */
    val recognizedPerGame: Double? = null,
    val times: List<RecognitionTimes> = emptyList(),
) {
    /** Recognized rounds as a share of all rounds, rounded down so that only a perfect record shows 100 %. */
    val successRate: Double?
        get() = if (rounds == 0) null else (recognized * PERCENT / rounds).toDouble() / PERCENT

    val isEmpty: Boolean
        get() = rounds == 0 && finishedGames == 0 && endedEarly == 0
}

private const val PERCENT = 100

internal fun PlayerStats.summary(filter: StatsFilter): StatsSummary {
    val roundTallies = rounds.filterKeys { it.matches(filter) }.values
    val gameTallies = games.filterKeys { it.matches(filter) }
    val finished = gameTallies.values.sumOf { it.finished }
    val challenges =
        gameTallies.filterKeys { it.format == GameFormat.POINTS_CHALLENGE }.values.filter { it.finished > 0 }
    val streaks = gameTallies.filterKeys { it.format == GameFormat.ALL_YOU_CAN_DRAW }.values.filter { it.finished > 0 }
    return StatsSummary(
        finishedGames = finished,
        endedEarly = gameTallies.values.sumOf { it.endedEarly },
        wins = gameTallies.values.sumOf { it.wins },
        perfectGames = gameTallies.values.sumOf { it.perfect },
        rounds = roundTallies.sumOf { it.rounds },
        recognized = roundTallies.sumOf { it.recognized },
        timedOut = roundTallies.sumOf { it.timedOut },
        skipped = roundTallies.sumOf { it.skipped },
        writingDetected = roundTallies.sumOf { it.writingDetected },
        leftEarly = roundTallies.sumOf { it.leftEarly },
        bestScore = challenges.mapNotNull { it.bestScore }.maxOrNull(),
        averageScore = challenges.takeIf { it.isNotEmpty() }?.averageScore(),
        bestStreak = streaks.maxOfOrNull { it.bestStreak },
        recognizedPerGame =
            if (finished == 0) null else gameTallies.values.sumOf { it.recognized } / finished.toDouble(),
        times = recognitionTimes(filter),
    )
}

private fun List<GameTally>.averageScore(): Int = (sumOf { it.scoreTotal } / sumOf { it.finished }).toInt()

private fun PlayerStats.recognitionTimes(filter: StatsFilter): List<RecognitionTimes> {
    val difficulties = filter.difficulty?.let { listOf(it) } ?: DrawingDifficulty.entries
    return difficulties.mapNotNull { difficulty ->
        val tallies =
            // Pictures of the journey have no time limit and so no time that compares to the others.
            rounds
                .filterKeys { it.matches(filter.copy(difficulty = difficulty)) }
                .values
                .filter { it.fastestMs != null }
        val fastest = tallies.mapNotNull { it.fastestMs }.minOrNull()
        val slowest = tallies.mapNotNull { it.slowestMs }.maxOrNull()
        if (fastest == null || slowest == null) {
            null
        } else {
            RecognitionTimes(
                difficulty = difficulty,
                fastestMs = fastest,
                averageMs = tallies.sumOf { it.recognitionTotalMs } / tallies.sumOf { it.recognized },
                slowestMs = slowest,
            )
        }
    }
}

private fun RoundKey.matches(filter: StatsFilter): Boolean =
    mode in filter.mode.modes &&
        (filter.format == null || format == filter.format) &&
        (filter.difficulty == null || difficulty == filter.difficulty)

private fun GameKey.matches(filter: StatsFilter): Boolean =
    mode in filter.mode.modes &&
        (filter.format == null || format == filter.format) &&
        (filter.difficulty == null || gameMode.fixedModel == filter.difficulty)
