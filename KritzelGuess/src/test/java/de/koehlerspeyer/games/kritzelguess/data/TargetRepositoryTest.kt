/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.data

import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class TargetRepositoryTest {
    @Test
    fun fiveDistinctTargets() {
        val labels = List(100) { "target_$it" }
        repeat(100) { seed ->
            val repository = TargetRepository(labels, Random(seed))
            val gameTargets = List(5) { repository.nextTarget() }
            assertEquals(5, gameTargets.distinct().size)
            assertTrue(gameTargets.all(labels::contains))
        }
    }

    @Test
    fun catalogBagAvoidsBoundaryRepeat() {
        val labels = listOf("cat", "fish", "tree")
        val a = TargetRepository(labels, Random(7))
        val b = TargetRepository(labels, Random(7))
        val sequence = List(300) { a.nextTarget() }
        assertEquals(sequence, List(300) { b.nextTarget() })
        sequence.chunked(3).forEach { assertEquals(labels.toSet(), it.toSet()) }
        sequence.zipWithNext().forEach { (x, y) -> assertNotEquals(x, y) }
    }

    @Test
    fun oneLabelAndEmptyCatalog() {
        val repo = TargetRepository(listOf("cat"))
        repeat(5) { assertEquals("cat", repo.nextTarget()) }
        assertThrows(IllegalArgumentException::class.java) { TargetRepository(emptyList()) }
    }

    @Test
    fun labelsKeepOrderAndDisplay() {
        val source = '\uFEFF' + listOf("  Tree", "CAT", "fish", "").joinToString("\r\n")
        val catalog = LabelCatalog.parse(source)
        assertEquals(listOf("tree", "cat", "fish"), catalog.ids)
        assertEquals("CAT", catalog.displayName("cat"))
        listOf("", "cat\n\nfish", "cat\n CAT ").forEach {
            assertThrows(IllegalArgumentException::class.java) { LabelCatalog.parse(it) }
        }
    }
}
