/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui

import de.koehlerspeyer.games.kritzelguess.multiplayer.PlayerSymbol
import org.junit.Assert.assertEquals
import org.junit.Test

class SymbolPickerOrderTest {
    @Test
    fun offersEverySymbolOnce() {
        assertEquals(PlayerSymbol.entries.size, PICKER_ORDER.size)
        assertEquals(PlayerSymbol.entries.toSet(), PICKER_ORDER.toSet())
    }
}
