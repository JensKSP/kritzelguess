/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.game.multiplayer

internal object MultiplayerLimits {
    const val MIN_PLAYERS = 2
    const val MIN_ACTIVE_PLAYERS = 1
    const val MAX_PLAYERS = 4
    const val MAX_ROUNDS = 12
    const val MAX_IDENTIFIER_LENGTH = 128
    const val MAX_NAME_LENGTH = 64
    const val MIN_DURATION_MS = 30_000L
    const val MAX_DURATION_MS = 120_000L
    const val TIMER_STEP_MS = 15_000L
    const val MAX_COLLECTION_GRACE_MS = MULTIPLAYER_DELIVERY_GRACE_MS + MULTIPLAYER_MAX_CLOCK_UNCERTAINTY_MS
    const val MAX_ROUND_SPAN_MS = MAX_DURATION_MS + MAX_COLLECTION_GRACE_MS
    const val MAX_DETAILED_ROUNDS = 100
    const val PHASE_WAIT_MS = 20_000L
    const val REVEAL_PLAYBACK_MS = 10_000L
}
