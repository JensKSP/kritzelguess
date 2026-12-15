/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.game

import de.koehlerspeyer.games.kritzelguess.ml.DrawingDifficulty

internal const val DEFAULT_TIME_PERCENT = 100
internal val DRAWING_TIME_PERCENT = 25..200 step 25

/** Always scale the level's original budget. A quarter of a Medium round is exactly 11,250 ms. */
internal fun DrawingDifficulty.drawingTimeMs(percent: Int): Long {
    require(percent in DRAWING_TIME_PERCENT)
    return defaultRoundDurationMs * percent / DEFAULT_TIME_PERCENT
}

internal val MIN_DRAWING_TIME_MS = DrawingDifficulty.HARD.drawingTimeMs(DRAWING_TIME_PERCENT.first)

internal data class PlayDefaults(
    val format: GameFormat,
    val modes: Map<GameFormat, GameMode>,
    val timePercent: Int,
)
