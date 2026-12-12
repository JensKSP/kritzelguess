/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.data

import de.koehlerspeyer.games.kritzelguess.multiplayer.LobbyWire
import de.koehlerspeyer.games.kritzelguess.multiplayer.NearbyLimits
import org.junit.Assert.assertEquals
import org.junit.Test

class ProfileNameTest {
    @Test
    fun controlCharactersAndSpacesGo() {
        assertEquals("Mia", profileName(" Mi\u0007a\n "))
        assertEquals("Mia", profileName("\u0007 Mia"))
        assertEquals("", profileName(" \u0000 "))
    }

    @Test
    fun longNamesStopBetweenCharacters() {
        assertEquals("abcdefghijklmn\uD83D\uDE00", profileName("abcdefghijklmn\uD83D\uDE00x"))
        assertEquals("abcdefghijklmno", profileName("abcdefghijklmno\uD83D\uDE00x"))
        assertEquals("abcdefghijklmno", profileName("abcdefghijklmno x"))
    }

    @Test
    fun invisibleNamesAreNoNames() {
        assertEquals("", profileName("\u200B"))
        assertEquals("", profileName("\u2060 \u200B"))
        assertEquals("", profileName("\uFE0F\u034F"))
        assertEquals("", profileName("\u3164\u2800"))
        assertEquals("", profileName("\u0301"))
        assertEquals("e\u0301", profileName("e\u0301"))
        // A joiner inside an emoji stays.
        val family = "\uD83D\uDC68\u200D\uD83D\uDC67"
        assertEquals("Mia $family", profileName("Mia $family"))
    }

    @Test
    fun theLobbyShowsTheSameName() {
        val typed =
            listOf(
                "Mia",
                " Mi\u0007a ",
                "\u0007 Mia",
                "abcdefghijklmno x",
                "abcdefghijklmn\uD83D\uDE00x",
                "\u00e9".repeat(20),
            )
        typed.map(::profileName).forEach { name ->
            val lobby =
                LobbyWire.safeName(
                    value = name,
                    maxBytes = NearbyLimits.NAME_BYTES,
                    maxCharacters = NearbyLimits.NICKNAME_CHARACTERS,
                )
            assertEquals(name, lobby)
        }
    }
}
