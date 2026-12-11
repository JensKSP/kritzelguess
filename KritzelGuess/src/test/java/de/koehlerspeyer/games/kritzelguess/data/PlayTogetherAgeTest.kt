/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.data

import org.junit.Assert.assertEquals
import org.junit.Test

class PlayTogetherAgeTest {
    @Test
    fun agesSixAndOlderAreAllowed() {
        assertEquals(
            AgeCheckDecision.ALLOWED,
            decideAgeBand(lower = 13, upper = 15, isApprovalBlocked = false, isSharingRequired = false),
        )
        assertEquals(
            AgeCheckDecision.ALLOWED,
            decideAgeBand(lower = 16, upper = 17, isApprovalBlocked = false, isSharingRequired = false),
        )
        assertEquals(
            AgeCheckDecision.ALLOWED,
            decideAgeBand(lower = 18, upper = null, isApprovalBlocked = false, isSharingRequired = true),
        )
    }

    @Test
    fun onlyConfirmedUnderSixIsBlocked() {
        listOf(0 to 5, 5 to 5).forEach { (lower, upper) ->
            assertEquals(
                AgeCheckDecision.BELOW_MULTIPLAYER_AGE,
                decideAgeBand(lower = lower, upper = upper, isApprovalBlocked = false, isSharingRequired = false),
            )
        }
        listOf(6 to 6, 6 to null, 0 to 6, 0 to 12, 0 to null).forEach { (lower, upper) ->
            assertEquals(
                AgeCheckDecision.ALLOWED,
                decideAgeBand(lower = lower, upper = upper, isApprovalBlocked = false, isSharingRequired = false),
            )
        }
        assertEquals(
            AgeCheckDecision.PARENT_APPROVAL,
            decideAgeBand(lower = 0, upper = 5, isApprovalBlocked = true, isSharingRequired = false),
        )
    }

    @Test
    fun parentApprovalOverridesAge() {
        assertEquals(
            AgeCheckDecision.PARENT_APPROVAL,
            decideAgeBand(lower = 18, upper = null, isApprovalBlocked = true, isSharingRequired = false),
        )
    }

    @Test
    fun unknownMandatoryAgeIsBlocked() {
        assertEquals(
            AgeCheckDecision.VERIFY_WITH_PLAY,
            decideAgeBand(lower = null, upper = null, isApprovalBlocked = false, isSharingRequired = true),
        )
        assertEquals(
            AgeCheckDecision.NO_SIGNAL,
            decideAgeBand(lower = null, upper = null, isApprovalBlocked = false, isSharingRequired = false),
        )
    }

    @Test
    fun invalidBandsRetry() {
        listOf(15 to 13, -1 to 5, 130 to 140).forEach { (lower, upper) ->
            assertEquals(
                AgeCheckDecision.RETRY,
                decideAgeBand(lower = lower, upper = upper, isApprovalBlocked = false, isSharingRequired = false),
            )
        }
        assertEquals(
            AgeCheckDecision.RETRY,
            decideAgeBand(lower = null, upper = 15, isApprovalBlocked = false, isSharingRequired = false),
        )
    }
}
