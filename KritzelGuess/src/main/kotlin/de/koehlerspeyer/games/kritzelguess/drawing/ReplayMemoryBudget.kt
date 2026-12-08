/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.drawing

/** Includes event objects, playback references, path geometry and per-stroke cache overhead. */
internal object ReplayMemoryBudget {
    const val MAX_RESIDENT_BYTES = 32L * 1024 * 1024
    private const val BYTES_PER_EVENT = 128L
    private const val BYTES_PER_STROKE = 256L
    private const val REPLAY_OVERHEAD_BYTES = 64L * 1024

    fun estimate(replay: DrawingReplay): Long =
        REPLAY_OVERHEAD_BYTES +
            replay.events.size * BYTES_PER_EVENT +
            replay.events.count { it.type == DrawingReplayEventType.BEGIN } * BYTES_PER_STROKE

    /** Evict oldest decoded recordings first; encoded transport data and result scores are independent. */
    fun retain(
        existing: Map<String, DrawingReplay>,
        playerId: String,
        replay: DrawingReplay,
    ): Map<String, DrawingReplay> {
        val retained = LinkedHashMap(existing)
        retained.remove(playerId)
        if (estimate(replay) <= MAX_RESIDENT_BYTES) retained[playerId] = replay
        var total = retained.values.sumOf(::estimate)
        while (total > MAX_RESIDENT_BYTES) {
            val oldest = retained.entries.first()
            total -= estimate(oldest.value)
            retained.remove(oldest.key)
        }
        return retained
    }
}
