/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ml

internal data class ModelTiming(val firstDelayMs: Long, val intervalMs: Long, val durationMs: Long)

internal enum class DoodleModel(
    val displayName: String,
    val classCount: Int,
    val maximumScore: Int,
    val recognitionThreshold: Float,
    private val timing: ModelTiming,
) {
    QUICK_DRAW_100(
        displayName = "Quick Draw 100",
        classCount = 100,
        maximumScore = 1000,
        recognitionThreshold = .80f,
        timing = ModelTiming(firstDelayMs = 3000, intervalMs = 3000, durationMs = 60_000),
    ),
    QUICK_DRAW_200(
        displayName = "Quick Draw 200",
        classCount = 200,
        maximumScore = 1500,
        recognitionThreshold = .25f,
        timing = ModelTiming(firstDelayMs = 4000, intervalMs = 3000, durationMs = 45_000),
    ),
    QUICK_DRAW_345(
        displayName = "Sketchformer 345",
        classCount = 345,
        maximumScore = 2000,
        recognitionThreshold = .25f,
        timing = ModelTiming(firstDelayMs = 5000, intervalMs = 3000, durationMs = 30_000),
    );

    val defaultFirstGuessDelayMs: Long
        get() = timing.firstDelayMs

    val defaultGuessIntervalMs: Long
        get() = timing.intervalMs

    val defaultRoundDurationMs: Long
        get() = timing.durationMs
}
