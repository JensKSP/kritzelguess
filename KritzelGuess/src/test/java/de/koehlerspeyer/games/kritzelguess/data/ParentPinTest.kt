/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.data

import java.time.LocalDate
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ParentPinTest {
    @Test
    fun birthdayBoundaryIsExact() {
        val today = LocalDate.of(2026, 12, 10)
        assertTrue(isAdultBirthdate(birthdate = today.minusYears(18), today = today))
        assertFalse(isAdultBirthdate(birthdate = today.minusYears(18).plusDays(1), today = today))
        assertFalse(isAdultBirthdate(birthdate = today.plusDays(1), today = today))
        assertFalse(isAdultBirthdate(birthdate = today.minusYears(121), today = today))
    }

    @Test
    fun pinHashesHaveUniqueSalts() {
        val first = ParentPin.create("732946")
        val second = ParentPin.create("732946")
        assertNotEquals(first, second)
        assertFalse(first.contains("732946"))
        assertTrue(ParentPin.matches(pin = "732946", record = first))
        assertFalse(ParentPin.matches(pin = "123456", record = first))
    }

    @Test
    fun malformedRecordsFailClosed() {
        listOf("", "1:bad:record", "2:old:record", "1:a:b:c").forEach { record ->
            assertFalse(ParentPin.matches(pin = "732946", record = record))
        }
        listOf("", "12345", "1234567", "abcdef", "１２３４５６").forEach { pin ->
            assertFalse(isValidParentPin(pin))
        }
    }
}
