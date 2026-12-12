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
    fun namesKeepWholeCharacters() {
        // 15 letters and an emoji: a cut after 16 UTF-16 units would leave half of the emoji.
        assertEquals("abcdefghijklmno\uD83D\uDE00", limitPlayerName("abcdefghijklmno\uD83D\uDE00x"))
        assertEquals("abcdefghijklmnoe\u0301", limitPlayerName("abcdefghijklmnoe\u0301x"))
        assertEquals("Mia ", limitPlayerName("Mia "))
        assertEquals("", limitPlayerName(""))
    }

    @Test
    fun namesStayWithinNearbyBytes() {
        // Sixteen 4-byte emoji fill the 64-byte nearby budget exactly.
        val emoji = "\uD83D\uDE00"
        assertEquals(emoji.repeat(MAX_PLAYER_NAME_LENGTH), limitPlayerName(emoji.repeat(MAX_PLAYER_NAME_LENGTH + 1)))
        // One letter with thousands of accents is a single character but far too many bytes to save.
        assertEquals("ab", limitPlayerName("ab" + "a" + "\u0301".repeat(35_000)))
    }

    @Test
    fun countAndGuestSlotsAreChecked() {
        assertThrows(IllegalArgumentException::class.java) { PlayerSetup(0, guests) }
        assertThrows(IllegalArgumentException::class.java) { PlayerSetup(MAX_PLAYERS + 1, guests) }
        assertThrows(IllegalArgumentException::class.java) { PlayerSetup(2, guests.take(2)) }
    }
}
