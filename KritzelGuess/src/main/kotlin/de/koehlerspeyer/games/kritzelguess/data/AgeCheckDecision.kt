/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.data

internal enum class AgeCheckDecision {
    ALLOWED,
    UNDER_AGE,
    MANUAL_AGE,
    VERIFY_WITH_PLAY,
    PARENT_APPROVAL,
    RETRY,
}

/** A shared age band must establish eligibility without asking a child to override Google or their parent. */
internal fun decideAgeBand(
    lower: Int?,
    upper: Int?,
    isApprovalBlocked: Boolean,
    isSharingRequired: Boolean,
): AgeCheckDecision =
    when {
        isApprovalBlocked -> AgeCheckDecision.PARENT_APPROVAL
        lower == null && upper != null -> AgeCheckDecision.RETRY
        lower == null -> if (isSharingRequired) AgeCheckDecision.VERIFY_WITH_PLAY else AgeCheckDecision.MANUAL_AGE
        lower !in 0..MAX_PLAYER_AGE -> AgeCheckDecision.RETRY
        upper != null && (upper < lower || upper > MAX_PLAYER_AGE) -> AgeCheckDecision.RETRY
        lower >= PLAY_TOGETHER_MINIMUM_AGE -> AgeCheckDecision.ALLOWED
        upper != null && upper < PLAY_TOGETHER_MINIMUM_AGE -> AgeCheckDecision.UNDER_AGE
        else -> AgeCheckDecision.RETRY
    }

internal const val MAX_PLAYER_AGE = 120
