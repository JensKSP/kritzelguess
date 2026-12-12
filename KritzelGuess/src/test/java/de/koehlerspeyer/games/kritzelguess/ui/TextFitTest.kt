/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui

import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Test

/** Text wraps only between the pieces that the layout must give room to. */
class TextFitTest {
    @Test
    fun wordsAreThePieces() {
        assertEquals(listOf("Noch", "nicht", "gezeichnet"), "Noch nicht gezeichnet".unbreakablePieces(Locale.GERMAN))
        assertEquals(listOf("Sammelleidenschaft"), "Sammelleidenschaft".unbreakablePieces(Locale.GERMAN))
    }

    @Test
    fun punctuationStaysAttached() {
        assertEquals(listOf("All-Rounder", "badge"), "All-Rounder badge".unbreakablePieces(Locale.ENGLISH))
        assertEquals(listOf("Bilder,", "die"), "Bilder, die".unbreakablePieces(Locale.GERMAN))
    }

    @Test
    fun emptyTextHasNoPieces() {
        assertEquals(emptyList<String>(), "".unbreakablePieces(Locale.ENGLISH))
        assertEquals(emptyList<String>(), "  ".unbreakablePieces(Locale.ENGLISH))
    }
}
