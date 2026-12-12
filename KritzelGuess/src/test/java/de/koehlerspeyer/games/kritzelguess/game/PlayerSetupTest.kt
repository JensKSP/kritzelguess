/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.game

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class PlayerSetupTest {
    private val guests = listOf("Ben", "Cleo", "Dan")

    @Test
    fun playerOneAlwaysLeadsTheLineup() {
        assertEquals(listOf("Mia"), PlayerSetup().lineup("Mia"))
        assertEquals(listOf("Mia", "Ben"), PlayerSetup(2, guests).lineup("Mia"))
        assertEquals(listOf("Mia", "Ben", "Cleo", "Dan"), PlayerSetup(MAX_PLAYERS, guests).lineup("Mia"))
    }

    @Test
    fun fewerPlayersKeepGuests() {
        val solo = PlayerSetup(1, guests)
        assertEquals(emptyList<String>(), solo.activeGuests)
        assertEquals(guests, solo.guests)
    }

    @Test
    fun countAndGuestSlotsAreChecked() {
        assertThrows(IllegalArgumentException::class.java) { PlayerSetup(0, guests) }
        assertThrows(IllegalArgumentException::class.java) { PlayerSetup(MAX_PLAYERS + 1, guests) }
        assertThrows(IllegalArgumentException::class.java) { PlayerSetup(2, guests.take(2)) }
    }
}
