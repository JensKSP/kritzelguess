/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import de.koehlerspeyer.games.kritzelguess.data.HighScoreRepository
import de.koehlerspeyer.games.kritzelguess.data.HighScoreTable
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class HighScoreAndroidTest {

    @Test
    fun untouchedStartersRefresh() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val preferences = context.getSharedPreferences(HighScoreRepository.PREFERENCES_NAME, 0)
        val names = context.resources.getStringArray(R.array.high_score_starter_names).toList()
        val expected = HighScoreTable.starterEntries(names)
        val previousScores = listOf(4300, 3500, 2700, 2400, 2100, 1800, 1500, 1200, 900, 600)
        preferences.edit().apply {
            clear()
            putBoolean("initialized", true)
            expected.zip(previousScores).forEachIndexed { index, (entry, score) ->
                putString("name_$index", entry.name)
                putInt("score_$index", score)
                putString(
                    "details_$index",
                    entry.details
                        .replace(oldValue = "Difficult · 30 s", newValue = "Difficult · 60 s")
                        .replace(oldValue = "Easy · 60 s", newValue = "Easy · 30 s")
                        .replace(oldValue = "${entry.score} game pts", newValue = "$score game pts"),
                )
            }
            commit()
        }
        try {
            assertEquals(expected, HighScoreRepository(context).load())
            assertEquals(expected.first().score, preferences.getInt("score_0", 0))
            assertEquals(expected, HighScoreRepository(context).load())
            val played = HighScoreRepository(context).submit(names[0], 5000, "Difficult")
            assertEquals(played, HighScoreRepository(context).load())
        } finally {
            preferences.edit().clear().commit()
        }
    }

    @Test
    fun scoresPersist() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val preferences = context.getSharedPreferences(HighScoreRepository.PREFERENCES_NAME, 0)
        preferences.edit().clear().commit()
        try {
            HighScoreRepository(context).submit("Jens", 9999, "Random · 3 rounds")
            assertEquals("Jens", HighScoreRepository(context).load().first().name)
            assertEquals(9999, HighScoreRepository(context).load().first().score)
        } finally {
            preferences.edit().clear().commit()
        }
    }

    @Test
    fun oldScoresStayUnchanged() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val legacy = context.getSharedPreferences("high_scores", 0)
        val current = context.getSharedPreferences(HighScoreRepository.PREFERENCES_NAME, 0)
        legacy
            .edit()
            .clear()
            .putBoolean("initialized", true)
            .putString("name_0", "Old champion")
            .putInt("score_0", 9000)
            .putString("details_0", "Old scoring")
            .commit()
        current.edit().clear().commit()
        try {
            val original = legacy.all.toMap()
            val repository = HighScoreRepository(context)
            assertEquals("Old champion", repository.loadLegacy().single().name)
            assertFalse(repository.load().any { it.name == "Old champion" })
            repository.submit("New champion", 5000, "Time-based scoring")
            assertEquals("New champion", HighScoreRepository(context).load().first().name)
            assertEquals(original, legacy.all)
            assertEquals(9000, HighScoreRepository(context).loadLegacy().single().score)
        } finally {
            current.edit().clear().commit()
            legacy.edit().clear().commit()
        }
    }
}
