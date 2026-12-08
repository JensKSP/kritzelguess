/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.multiplayer

import org.junit.Assert.assertEquals
import org.junit.Test

class LobbyNamesTest {
    @Test
    fun aFreeNameStaysAsTyped() {
        assertEquals("Mia", LobbyNames.forRoster("Mia", taken = listOf("Ben", "Mia (2)")))
    }

    @Test
    fun takenNameGetsLowestFreeNumber() {
        assertEquals("Mia (2)", LobbyNames.forRoster("Mia", taken = listOf("Mia")))
        assertEquals("Mia (3)", LobbyNames.forRoster("Mia", taken = listOf("Mia", "Mia (2)")))
        assertEquals("Mia (2)", LobbyNames.forRoster("Mia", taken = listOf("Mia", "Mia (3)")))
    }

    @Test
    fun numberedNamesFitRosterLimits() {
        val long = "Maximilianeeeeee"
        assertEquals(NearbyLimits.NICKNAME_CHARACTERS, long.length)
        val numbered = LobbyNames.forRoster(long, taken = listOf(long))
        // The name is shortened, never the number.
        assertEquals("Maximilianee (2)", numbered)
        assertEquals(
            numbered,
            LobbyWire.safeName(
                value = numbered,
                maxBytes = NearbyLimits.NAME_BYTES,
                maxCharacters = NearbyLimits.NICKNAME_CHARACTERS,
            ),
        )
    }

    @Test
    fun listsNumberRepeatedNames() {
        assertEquals(
            listOf("Mia’s lobby", "Ben’s lobby", "Mia’s lobby (2)", "Mia’s lobby (3)"),
            LobbyNames.numbered(listOf("Mia’s lobby", "Ben’s lobby", "Mia’s lobby", "Mia’s lobby")),
        )
        // A name that already looks numbered is not shown twice either.
        assertEquals(listOf("A", "A (2)", "A (3)"), LobbyNames.numbered(listOf("A", "A (2)", "A")))
    }
}
