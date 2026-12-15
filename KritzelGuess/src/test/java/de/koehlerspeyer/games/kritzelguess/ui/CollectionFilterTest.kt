/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui

import de.koehlerspeyer.games.kritzelguess.game.DrawingTally
import de.koehlerspeyer.games.kritzelguess.ml.DrawingDifficulty
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CollectionFilterTest {
    private val catalogs =
        mapOf(
            DrawingDifficulty.EASY to listOf("sun", "apple", "cat"),
            DrawingDifficulty.MEDIUM to listOf("pineapple"),
            DrawingDifficulty.HARD to listOf("castle"),
        )
    private val drawings =
        mapOf(
            "apple" to DrawingTally(DrawingDifficulty.EASY, drawn = 3, recognized = 1),
            "cat" to DrawingTally(DrawingDifficulty.EASY, drawn = 1),
            "castle" to DrawingTally(DrawingDifficulty.HARD, drawn = 1, recognized = 1),
        )

    private fun matches(filter: CollectionFilter) = filter.results(catalogs, drawings) { it }

    @Test
    fun winsAcrossDifficulties() {
        val wins = CollectionFilter(isWonOnly = true)
        assertEquals(listOf("apple", "castle"), matches(wins))
        assertEquals(listOf("castle"), matches(wins.copy(difficulty = DrawingDifficulty.HARD)))
        assertTrue(matches(wins.copy(difficulty = DrawingDifficulty.MEDIUM)).isEmpty())
    }

    @Test
    fun searchCombinesWithFilters() {
        val search = CollectionFilter(query = "  ApPLe ")
        assertEquals(listOf("apple", "pineapple"), matches(search))
        assertEquals(listOf("apple"), matches(search.copy(isWonOnly = true)))
        assertEquals(listOf("pineapple"), matches(search.copy(difficulty = DrawingDifficulty.MEDIUM)))
        assertTrue(matches(search.copy(difficulty = DrawingDifficulty.HARD)).isEmpty())
        assertEquals(catalogs.values.flatten(), matches(search.copy(query = "  ")))
    }

    @Test
    fun uppercaseMatchesSharpS() {
        val filter = CollectionFilter(query = "FUSSBALL")
        val prompts = mapOf(DrawingDifficulty.EASY to listOf("football"))
        assertEquals(listOf("football"), filter.results(prompts, drawings) { "Fußball" })
    }

    @Test
    fun matchesLocalizedNames() {
        val names = mapOf("sun" to "Sonne", "apple" to "Apfel", "cat" to "Katze")
        val filter = CollectionFilter(difficulty = DrawingDifficulty.EASY, query = "PFEL")
        assertEquals(listOf("apple"), filter.results(catalogs, drawings, names::getValue))
        assertTrue(filter.copy(query = "apple").results(catalogs, drawings, names::getValue).isEmpty())
    }
}
