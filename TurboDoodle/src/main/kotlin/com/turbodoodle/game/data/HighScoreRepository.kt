/*
 * Copyright (c) 2026 Jens Köhler <jens+turbodoodle@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package com.turbodoodle.game.data

import android.content.Context
import androidx.core.content.edit
import com.turbodoodle.game.R
import com.turbodoodle.game.game.GameState
import com.turbodoodle.game.game.RoundResult
import kotlin.math.roundToInt

data class HighScoreEntry(val name: String, val score: Int, val details: String = "")

object HighScoreTable {
    const val MAX_ENTRIES = 10
    const val MAX_NAME_LENGTH = 16

    private val legacyStarters =
        listOf(
            HighScoreEntry("Doodle Dana", 4300, "Difficult · 60 s · 4300 game pts"),
            HighScoreEntry("Pixel Pete", 3500, "Medium · 45 s · 3500 game pts"),
            HighScoreEntry("Mira Marker", 3000, "Easy · 30 s · 3000 game pts"),
            HighScoreEntry("Sketchy Sam", 2400, "Easy · 30 s · 2400 game pts"),
            HighScoreEntry("Inky Ivy", 2100, "Easy · 30 s · 2100 game pts"),
            HighScoreEntry("Noodle Nina", 1800, "Easy · 30 s · 1800 game pts"),
            HighScoreEntry("Scribble Sid", 1500, "Easy · 30 s · 1500 game pts"),
            HighScoreEntry("Pencil Paul", 1200, "Easy · 30 s · 1200 game pts"),
            HighScoreEntry("Crayon Kim", 900, "Easy · 30 s · 900 game pts"),
            HighScoreEntry("Chalk Charlie", 600, "Easy · 30 s · 600 game pts"),
        )

    fun starterEntries(names: List<String>): List<HighScoreEntry> {
        require(names.size == legacyStarters.size)
        return legacyStarters.mapIndexed { index, entry -> entry.copy(name = names[index]) }
    }

    /** Refresh only an untouched starter table; never rewrite a table containing earned scores. */
    fun refreshStarterNames(entries: List<HighScoreEntry>, names: List<String>): List<HighScoreEntry> =
        if (entries == legacyStarters) starterEntries(names) else entries

    fun insert(entries: List<HighScoreEntry>, name: String, score: Int, details: String = ""): List<HighScoreEntry> {
        val cleanName = name.trim().take(MAX_NAME_LENGTH)
        if (cleanName.isEmpty() || score < 0) return entries.sortedByDescending { it.score }.take(MAX_ENTRIES)
        return (entries + HighScoreEntry(cleanName, score, details)).sortedByDescending { it.score }.take(MAX_ENTRIES)
    }

    fun qualifies(entries: List<HighScoreEntry>, score: Int): Boolean =
        entries.size < MAX_ENTRIES || score >= entries.minOf { it.score }

    /** Each player earns a leaderboard entry from their own completed set of rounds. */
    fun completedPlayerEntries(state: GameState): List<HighScoreEntry> =
        state.players.mapIndexedNotNull { index, name ->
            val rounds = state.resultsForPlayer(index)
            if (name.isBlank() || rounds.size != state.totalRounds) null
            else HighScoreEntry(name, normalizedScore(rounds), details(rounds))
        }

    /** Equivalent three-round score at each model's standard time limit. */
    fun normalizedScore(rounds: List<RoundResult>, standardRounds: Int = 3): Int {
        if (rounds.isEmpty()) return 0
        val adjusted = rounds.sumOf { round ->
            val timeFactor = (round.model.defaultRoundDurationMs.toDouble() / round.timeLimitMs).coerceAtMost(1.0)
            round.points * timeFactor
        }
        return (adjusted / rounds.size * standardRounds).roundToInt()
    }

    fun details(rounds: List<RoundResult>): String {
        val models =
            rounds
                .map { it.model }
                .distinct()
                .joinToString(" / ") {
                    when (it.classCount) {
                        100 -> "Easy"
                        200 -> "Medium"
                        else -> "Difficult"
                    }
                }
        val times = rounds.map { it.timeLimitMs / 1000 }.distinct().joinToString(" / ")
        return "$models · $times s · ${rounds.sumOf { it.points }} game pts"
    }
}

class HighScoreRepository(context: Context) {
    private val preferences = context.applicationContext.getSharedPreferences("high_scores", 0)
    private val starterNames = context.resources.getStringArray(R.array.high_score_starter_names).toList()

    fun load(): List<HighScoreEntry> {
        if (!preferences.getBoolean("initialized", false)) {
            save(HighScoreTable.starterEntries(starterNames))
        }
        val entries =
            (0 until HighScoreTable.MAX_ENTRIES)
                .mapNotNull { index ->
                    val name = preferences.getString("name_$index", null) ?: return@mapNotNull null
                    HighScoreEntry(
                        name,
                        preferences.getInt("score_$index", 0),
                        preferences.getString("details_$index", "") ?: "",
                    )
                }
                .sortedByDescending { it.score }
        return HighScoreTable.refreshStarterNames(entries, starterNames).also { updated ->
            if (updated != entries) save(updated)
        }
    }

    fun submit(name: String, score: Int, details: String): List<HighScoreEntry> =
        HighScoreTable.insert(load(), name, score, details).also(::save)

    private fun save(entries: List<HighScoreEntry>) {
        preferences.edit {
            clear()
            putBoolean("initialized", true)
            entries.take(HighScoreTable.MAX_ENTRIES).forEachIndexed { index, entry ->
                putString("name_$index", entry.name)
                putInt("score_$index", entry.score)
                putString("details_$index", entry.details)
            }
        }
    }
}
