/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ml

internal data class ModelTiming(val firstDelayMs: Long, val intervalMs: Long, val durationMs: Long)

internal enum class DrawingDifficulty(
    val preferenceKey: String,
    val classCount: Int,
    val maximumScore: Int,
    private val timing: ModelTiming,
) {
    EASY(
        preferenceKey = "QUICK_DRAW_100",
        classCount = 150,
        maximumScore = 1000,
        timing = ModelTiming(firstDelayMs = 3000, intervalMs = 3000, durationMs = 60_000),
    ),
    MEDIUM(
        preferenceKey = "QUICK_DRAW_200",
        classCount = 300,
        maximumScore = 1500,
        timing = ModelTiming(firstDelayMs = 4000, intervalMs = 3000, durationMs = 45_000),
    ),
    HARD(
        preferenceKey = "QUICK_DRAW_345",
        classCount = 500,
        maximumScore = 2000,
        timing = ModelTiming(firstDelayMs = 5000, intervalMs = 3000, durationMs = 30_000),
    );

    val defaultFirstGuessDelayMs: Long
        get() = timing.firstDelayMs

    val defaultGuessIntervalMs: Long
        get() = timing.intervalMs

    val defaultRoundDurationMs: Long
        get() = timing.durationMs
}
