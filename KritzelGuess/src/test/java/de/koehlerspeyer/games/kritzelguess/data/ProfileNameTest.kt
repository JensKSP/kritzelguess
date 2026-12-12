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
        assertEquals("abcdefghijklmno\uD83D\uDE00", profileName("abcdefghijklmno\uD83D\uDE00x"))
        assertEquals("abcdefghijklmno", profileName("abcdefghijklmno x"))
    }

    @Test
    fun theLobbyShowsTheSameName() {
        val typed = listOf("Mia", " Mi\u0007a ", "\u0007 Mia", "abcdefghijklmno x", "abcdefghijklmno\uD83D\uDE00x")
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
