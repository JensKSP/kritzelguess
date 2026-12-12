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
        // An emoji or accented letter that crosses the 16th unit goes whole, never by half.
        assertEquals("abcdefghijklmn\uD83D\uDE00", limitPlayerName("abcdefghijklmn\uD83D\uDE00x"))
        assertEquals("abcdefghijklmno", limitPlayerName("abcdefghijklmno\uD83D\uDE00x"))
        assertEquals("abcdefghijklmno", limitPlayerName("abcdefghijklmnoe\u0301x"))
        assertEquals("Mia ", limitPlayerName("Mia "))
        assertEquals("", limitPlayerName(""))
    }

    @Test
    fun limitHoldsForLongCharacters() {
        val emoji = "\uD83D\uDE00"
        assertEquals(emoji.repeat(MAX_PLAYER_NAME_LENGTH / 2), limitPlayerName(emoji.repeat(MAX_PLAYER_NAME_LENGTH)))
        // Current Unicode data keeps this Kannada pair together; older Android versions may keep the consonant alone.
        assertEquals("abcdefghijklmno", limitPlayerName("abcdefghijklmno\u0C95\u0CF3"))
        // One letter with thousands of accents is a single character but far too long to save.
        assertEquals("ab", limitPlayerName("ab" + "a" + "\u0301".repeat(35_000)))
    }

    @Test
    fun countAndGuestSlotsAreChecked() {
        assertThrows(IllegalArgumentException::class.java) { PlayerSetup(0, guests) }
        assertThrows(IllegalArgumentException::class.java) { PlayerSetup(MAX_PLAYERS + 1, guests) }
        assertThrows(IllegalArgumentException::class.java) { PlayerSetup(2, guests.take(2)) }
    }
}
