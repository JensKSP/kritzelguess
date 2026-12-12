/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.game

import de.koehlerspeyer.games.kritzelguess.ml.DrawingDifficulty
import java.util.UUID

/** A recognized round at 9 s is neither a lightning round nor a photo finish on any difficulty. */
internal fun playedRound(
    target: String = "apple",
    difficulty: DrawingDifficulty = DrawingDifficulty.EASY,
    outcome: StatsOutcome = StatsOutcome.RECOGNIZED,
    elapsedMs: Long = 9_000,
    timeLimitMs: Long = difficulty.defaultRoundDurationMs,
) =
    PlayedRound(
        targetId = target,
        difficulty = difficulty,
        outcome = outcome,
        elapsedMs = elapsedMs,
        timeLimitMs = timeLimitMs,
    )

internal fun playedGame(
    rounds: List<PlayedRound> = List(3) { playedRound(target = "drawing_$it") },
    isFinished: Boolean = true,
) =
    PlayedGame(
        key = UUID.randomUUID().toString(),
        mode = PlayMode.SOLO,
        format = GameFormat.POINTS_CHALLENGE,
        gameMode = GameMode.EASY,
        rounds = rounds,
        isFinished = isFinished,
        score = 1000,
    )

/** The game as a multiplayer result of Player 1. */
internal fun PlayedGame.ranked(rank: Int? = 1, playerCount: Int = 2, mode: PlayMode = PlayMode.NEARBY) =
    copy(mode = mode, playerCount = playerCount, rank = rank)

internal fun PlayerStats.recordAll(games: Iterable<PlayedGame>): PlayerStats =
    games.fold(this) { stats, game -> stats.record(game) }

internal class MemoryPlayerStatsStore(var stats: PlayerStats = PlayerStats()) : PlayerStatsStore {
    var saves = 0
        private set

    override fun load(): PlayerStats = stats

    override fun save(stats: PlayerStats) {
        saves++
        this.stats = stats
    }
}
