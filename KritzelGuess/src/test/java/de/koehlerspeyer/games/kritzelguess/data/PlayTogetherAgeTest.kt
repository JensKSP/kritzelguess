/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.data

import java.time.LocalDate
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PlayTogetherAgeTest {
    private val today = LocalDate.of(2026, 12, 10)
    private val minimumAgeBirthday = today.minusYears(PLAY_TOGETHER_MINIMUM_AGE.toLong())

    @Test
    fun unlocksOnMinimumAgeBirthday() {
        assertTrue(isPlayTogetherAge(birth = minimumAgeBirthday, today = today))
        assertFalse(isPlayTogetherAge(birth = minimumAgeBirthday.plusDays(1), today = today))
    }

    @Test
    fun leapDayBirthdaysUnlock() {
        val leapBirthday = LocalDate.of(2008, 2, 29)
        assertFalse(isPlayTogetherAge(birth = leapBirthday, today = LocalDate.of(2024, 2, 28)))
        assertTrue(isPlayTogetherAge(birth = leapBirthday, today = LocalDate.of(2024, 2, 29)))
    }

    @Test
    fun rejectsChildrenAndFutureDates() {
        assertFalse(isPlayTogetherAge(birth = today.minusYears(12), today = today))
        assertFalse(isPlayTogetherAge(birth = today.plusDays(1), today = today))
        assertTrue(isPlayTogetherAge(birth = today.minusYears(40), today = today))
    }
}
