/*
 * Copyright (c) 2026 Jens Köhler <jens+turbodoodle@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package com.turbodoodle.game.data

import com.turbodoodle.game.game.RoundOutcome
import com.turbodoodle.game.game.RoundResult
import com.turbodoodle.game.ml.DoodleModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HighScoreTableTest {
    private val starterNames = List(10) { "Starter $it" }
    private val defaults = HighScoreTable.starterEntries(starterNames)

    @Test
    fun refreshesUntouchedStartersButPreservesEarnedScores() {
        val oldNames =
            listOf(
                "Doodle Dana",
                "Pixel Pete",
                "Mira Marker",
                "Sketchy Sam",
                "Inky Ivy",
                "Noodle Nina",
                "Scribble Sid",
                "Pencil Paul",
                "Crayon Kim",
                "Chalk Charlie",
            )
        val oldTable = HighScoreTable.starterEntries(oldNames)
        assertEquals(defaults, HighScoreTable.refreshStarterNames(oldTable, starterNames))
        val played = HighScoreTable.insert(oldTable, "Ada", 5000, "Difficult")
        assertEquals(played, HighScoreTable.refreshStarterNames(played, starterNames))
        assertEquals(emptyList<HighScoreEntry>(), HighScoreTable.refreshStarterNames(emptyList(), starterNames))
    }

    @Test
    fun insertsInOrderAndKeepsTen() {
        val updated = HighScoreTable.insert(defaults, "New Player", 2500, "Easy")
        assertEquals(10, updated.size)
        assertEquals("New Player", updated[3].name)
        assertEquals(2500, updated[3].score)
        assertFalse(updated.any { it.score == 600 })
    }

    @Test
    fun trimsNameToSixteenCharacters() {
        val updated = HighScoreTable.insert(emptyList(), "  Sixteen letters!! extra", 42)
        assertEquals(16, updated.single().name.length)
        assertEquals("Sixteen letters!", updated.single().name)
    }

    @Test
    fun qualificationUsesCurrentTenthPlace() {
        assertTrue(HighScoreTable.qualifies(defaults, 600))
        assertFalse(HighScoreTable.qualifies(defaults, 599))
    }

    @Test
    fun normalizesRoundsAndOnlyPenalizesExtraTime() {
        val standard =
            RoundResult(
                "cat",
                1000,
                1500,
                RoundOutcome.RECOGNIZED,
                model = DoodleModel.QUICK_DRAW_200,
                timeLimitMs = 45000,
            )
        assertEquals(4500, HighScoreTable.normalizedScore(listOf(standard)))
        assertEquals(4500, HighScoreTable.normalizedScore(List(3) { standard }))
        assertEquals(2250, HighScoreTable.normalizedScore(listOf(standard.copy(timeLimitMs = 90000))))
        assertEquals(4500, HighScoreTable.normalizedScore(listOf(standard.copy(timeLimitMs = 30000))))
    }
}
