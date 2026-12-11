/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.data

internal enum class AgeCheckDecision {
    ALLOWED,
    NO_SIGNAL,
    BELOW_MULTIPLAYER_AGE,
    VERIFY_WITH_PLAY,
    PARENT_APPROVAL,
    RETRY,
}

/** Only a range entirely below six proves multiplayer ineligibility; Google approval takes precedence. */
internal fun decideAgeBand(
    lower: Int?,
    upper: Int?,
    isApprovalBlocked: Boolean,
    isSharingRequired: Boolean,
): AgeCheckDecision =
    when {
        isApprovalBlocked -> AgeCheckDecision.PARENT_APPROVAL
        lower == null && upper != null -> AgeCheckDecision.RETRY
        lower == null -> if (isSharingRequired) AgeCheckDecision.VERIFY_WITH_PLAY else AgeCheckDecision.NO_SIGNAL
        lower !in 0..MAX_PLAYER_AGE -> AgeCheckDecision.RETRY
        upper != null && (upper < lower || upper > MAX_PLAYER_AGE) -> AgeCheckDecision.RETRY
        upper != null && upper < MIN_MULTIPLAYER_AGE -> AgeCheckDecision.BELOW_MULTIPLAYER_AGE
        else -> AgeCheckDecision.ALLOWED
    }

internal const val MIN_MULTIPLAYER_AGE = 6
internal const val MAX_PLAYER_AGE = 120
