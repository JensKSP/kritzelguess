/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.multiplayer

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PlayerSymbolTest {
    @Test
    fun keepFreeChoice() {
        assertEquals(PlayerSymbol.STAG, PlayerSymbol.forRoster(PlayerSymbol.STAG, taken = listOf(PlayerSymbol.HAT)))
    }

    @Test
    fun clashTakesFirstFreeSymbol() {
        val taken = listOf(PlayerSymbol.HAT, PlayerSymbol.TREE, PlayerSymbol.SQUIRREL)
        assertEquals(PlayerSymbol.PRETZEL, PlayerSymbol.forRoster(PlayerSymbol.TREE, taken = taken))
    }

    @Test
    fun fullLobbyLeavesSymbolsToSpare() {
        assertTrue(PlayerSymbol.entries.size > NearbyLimits.MAX_PLAYERS)
        val taken = PlayerSymbol.entries.takeLast(NearbyLimits.MAX_PLAYERS - 1)
        assertTrue(PlayerSymbol.forRoster(taken.first(), taken = taken) !in taken)
    }

    @Test
    fun unknownSavedChoiceIsHat() {
        assertEquals(PlayerSymbol.HAT, PlayerSymbol.fromSaved(null))
        assertEquals(PlayerSymbol.HAT, PlayerSymbol.fromSaved("UNICORN"))
        assertEquals(PlayerSymbol.FAWN, PlayerSymbol.fromSaved("FAWN"))
    }

    @Test
    fun retiredSymbolsKeepWireOrder() {
        assertEquals(PlayerSymbol.TREE, PlayerSymbol.fromSaved("TAP"))
        assertEquals(PlayerSymbol.SQUIRREL, PlayerSymbol.fromSaved("MUG"))
        assertEquals(PlayerSymbol.SQUIRREL, PlayerSymbol.fromSaved("CHOCOLATE"))
        assertEquals(PlayerSymbol.CASTLE, PlayerSymbol.fromSaved("MAYPOLE"))
        assertEquals(PlayerSymbol.TREE, PlayerSymbol.fromWire(1))
        assertEquals(PlayerSymbol.SQUIRREL, PlayerSymbol.fromWire(3))
        assertEquals(PlayerSymbol.CASTLE, PlayerSymbol.fromWire(7))
    }
}
