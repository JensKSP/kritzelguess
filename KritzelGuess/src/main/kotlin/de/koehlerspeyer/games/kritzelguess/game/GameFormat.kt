/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.game

import de.koehlerspeyer.games.kritzelguess.ml.DrawingDifficulty

internal enum class GameFormat {
    POINTS_CHALLENGE,
    ALL_YOU_CAN_DRAW;

    fun scoreAt(basePoints: Int, standardMs: Long, roundMs: Long, elapsedMs: Long = 0): Int =
        when (this) {
            POINTS_CHALLENGE ->
                ScoreCalculator(basePoints = basePoints, standardDurationMs = standardMs, roundDurationMs = roundMs)
                    .calculate(elapsedMs)
            ALL_YOU_CAN_DRAW -> if (elapsedMs < roundMs) 1 else 0
        }
}

internal enum class GameMode(val fixedModel: DrawingDifficulty? = null) {
    EASY(DrawingDifficulty.EASY),
    MEDIUM(DrawingDifficulty.MEDIUM),
    DIFFICULT(DrawingDifficulty.HARD),
    INCREASING,
    RANDOM;

    fun roundModels(): List<DrawingDifficulty> =
        when (this) {
            INCREASING -> listOf(DrawingDifficulty.EASY, DrawingDifficulty.MEDIUM, DrawingDifficulty.HARD)
            RANDOM -> DrawingDifficulty.entries.shuffled()
            EASY,
            MEDIUM,
            DIFFICULT -> listOf(requireNotNull(fixedModel))
        }
}
