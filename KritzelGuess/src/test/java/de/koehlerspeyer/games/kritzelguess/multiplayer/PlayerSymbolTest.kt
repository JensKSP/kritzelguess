/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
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
        val taken = listOf(PlayerSymbol.HAT, PlayerSymbol.TREE, PlayerSymbol.CHOCOLATE)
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
        assertEquals(PlayerSymbol.MAYPOLE, PlayerSymbol.fromSaved("MAYPOLE"))
    }

    @Test
    fun savedSymbolsKeepWireOrder() {
        assertEquals(PlayerSymbol.TREE, PlayerSymbol.fromSaved("TAP"))
        assertEquals(PlayerSymbol.CHOCOLATE, PlayerSymbol.fromSaved("MUG"))
        assertEquals(PlayerSymbol.TREE, PlayerSymbol.fromWire(1))
        assertEquals(PlayerSymbol.CHOCOLATE, PlayerSymbol.fromWire(3))
    }
}
