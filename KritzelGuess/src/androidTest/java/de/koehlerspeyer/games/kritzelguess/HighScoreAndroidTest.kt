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
import de.koehlerspeyer.games.kritzelguess.game.GameState
import de.koehlerspeyer.games.kritzelguess.game.RoundOutcome
import de.koehlerspeyer.games.kritzelguess.game.RoundResult
import de.koehlerspeyer.games.kritzelguess.ml.DrawingDifficulty
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class HighScoreAndroidTest {

    @Test
    fun completedAwardsAreIdempotent() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val preferences = context.getSharedPreferences(HighScoreRepository.PREFERENCES_NAME, 0)
        preferences.edit().clear().putBoolean("initialized", true).commit()
        try {
            val result =
                RoundResult(
                    target = "cat",
                    elapsedMilliseconds = 4_000,
                    points = 900,
                    outcome = RoundOutcome.RECOGNIZED,
                )
            val state =
                GameState(
                    players = listOf("Ada", "Lin"),
                    totalRounds = 1,
                    localSessionId = "first",
                    roundResults = listOf(result, result.copy(playerIndex = 1)),
                )
            val awarded = HighScoreRepository(context).submitCompleted(state)
            assertEquals(2, awarded.size)
            assertEquals(awarded, HighScoreRepository(context).submitCompleted(state))
            assertEquals(4, HighScoreRepository(context).submitCompleted(state.copy(localSessionId = "second")).size)
        } finally {
            preferences.edit().clear().commit()
        }
    }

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
    fun streakStartersAddedOnce() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val model = DrawingDifficulty.EASY
        val preferences = context.getSharedPreferences("high_scores_all_you_can_draw_${model.preferenceKey}", 0)
        val names = context.resources.getStringArray(R.array.high_score_starter_names).toList()
        val starters = HighScoreTable.streakStarterEntries(names, model)
        // Versions without starters saved every finished run, including runs of zero.
        preferences
            .edit()
            .clear()
            .putBoolean("initialized", true)
            .putString("name_0", "Ada")
            .putInt("score_0", 0)
            .putString("details_0", "Easy · 60 s · 0 game pts")
            .commit()
        try {
            assertEquals(starters, HighScoreRepository(context, model).load())
            assertTrue(preferences.getBoolean(HighScoreRepository.STREAK_STARTERS_KEY, false))
            val played = HighScoreRepository(context, model).submit("Ada", 7, "Easy · 60 s · 7 game pts")
            assertEquals(played, HighScoreRepository(context, model).load())
            preferences.edit().clear().commit()
            assertEquals(starters, HighScoreRepository(context, model).load())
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
