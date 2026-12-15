/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.data

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import de.koehlerspeyer.games.kritzelguess.R
import de.koehlerspeyer.games.kritzelguess.game.GameConfig
import de.koehlerspeyer.games.kritzelguess.game.GameFormat
import de.koehlerspeyer.games.kritzelguess.game.GameState
import de.koehlerspeyer.games.kritzelguess.game.RoundOutcome
import de.koehlerspeyer.games.kritzelguess.game.RoundResult
import de.koehlerspeyer.games.kritzelguess.game.ScoreCalculator
import de.koehlerspeyer.games.kritzelguess.game.limitPlayerName
import de.koehlerspeyer.games.kritzelguess.game.resultsForPlayer
import de.koehlerspeyer.games.kritzelguess.ml.DrawingDifficulty
import java.math.BigDecimal

internal data class HighScoreEntry(val name: String, val score: Int, val details: String = "")

internal object HighScoreTable {
    const val MAX_ENTRIES = 10
    private const val STREAK_NAME_SHIFT = 3

    // Keep the original table solely to recognize an untouched installation.
    private val previousStarterTemplates =
        listOf(
            HighScoreEntry("", 4300, "Difficult · 60 s · 4300 game pts"),
            HighScoreEntry("", 3500, "Medium · 45 s · 3500 game pts"),
            HighScoreEntry("", 2700, "Easy · 30 s · 2700 game pts"),
            HighScoreEntry("", 2400, "Easy · 30 s · 2400 game pts"),
            HighScoreEntry("", 2100, "Easy · 30 s · 2100 game pts"),
            HighScoreEntry("", 1800, "Easy · 30 s · 1800 game pts"),
            HighScoreEntry("", 1500, "Easy · 30 s · 1500 game pts"),
            HighScoreEntry("", 1200, "Easy · 30 s · 1200 game pts"),
            HighScoreEntry("", 900, "Easy · 30 s · 900 game pts"),
            HighScoreEntry("", 600, "Easy · 30 s · 600 game pts"),
        )

    // Three rounds at the standard time limit, with progressively slower recognition.
    // Even the best starter leaves room for a faster player to take first place.
    private val starterTemplates =
        listOf(
            starterEntry(DrawingDifficulty.HARD, 9_000),
            starterEntry(DrawingDifficulty.MEDIUM, 12_000),
            starterEntry(DrawingDifficulty.EASY, 12_000),
            starterEntry(DrawingDifficulty.EASY, 18_000),
            starterEntry(DrawingDifficulty.EASY, 24_000),
            starterEntry(DrawingDifficulty.EASY, 30_000),
            starterEntry(DrawingDifficulty.EASY, 36_000),
            starterEntry(DrawingDifficulty.EASY, 42_000),
            starterEntry(DrawingDifficulty.EASY, 48_000),
            starterEntry(DrawingDifficulty.EASY, 54_000),
        )

    // Streak lengths for All you can draw. A run has to beat tenth place, so it takes five drawings
    // in a row on Easy, four on Medium and three on Difficult. First place takes a long streak.
    private val streakStarterLengths =
        mapOf(
            DrawingDifficulty.EASY to listOf(20, 16, 13, 11, 9, 8, 7, 6, 5, 4),
            DrawingDifficulty.MEDIUM to listOf(15, 12, 10, 8, 7, 6, 5, 4, 4, 3),
            DrawingDifficulty.HARD to listOf(10, 8, 6, 5, 4, 4, 3, 3, 2, 2),
        )

    private fun starterEntry(model: DrawingDifficulty, elapsedMs: Long): HighScoreEntry {
        val points =
            ScoreCalculator(model.maximumScore, model.defaultRoundDurationMs, model.defaultRoundDurationMs)
                .calculate(elapsedMs)
        val rounds =
            List(GameConfig().rounds) {
                RoundResult(
                    target = "",
                    elapsedMilliseconds = elapsedMs,
                    points = points,
                    outcome = RoundOutcome.RECOGNIZED,
                    model = model,
                )
            }
        return HighScoreEntry("", rounds.sumOf { it.points }, details(rounds))
    }

    fun starterEntries(names: List<String>): List<HighScoreEntry> {
        require(names.size == starterTemplates.size)
        return starterTemplates.mapIndexed { index, entry -> entry.copy(name = names[index]) }
    }

    fun streakStarterEntries(names: List<String>, model: DrawingDifficulty): List<HighScoreEntry> {
        require(names.size == MAX_ENTRIES)
        // Each level lists the starter names in a different order.
        val shift = (model.ordinal + 1) * STREAK_NAME_SHIFT % names.size
        val shiftedNames = names.drop(shift) + names.take(shift)
        val points =
            GameFormat.ALL_YOU_CAN_DRAW.scoreAt(
                basePoints = model.maximumScore,
                standardMs = model.defaultRoundDurationMs,
                roundMs = model.defaultRoundDurationMs,
            )
        return streakStarterLengths.getValue(model).mapIndexed { index, length ->
            val rounds =
                List(length) {
                    RoundResult(
                        target = "",
                        elapsedMilliseconds = 0,
                        points = points,
                        outcome = RoundOutcome.RECOGNIZED,
                        model = model,
                    )
                }
            HighScoreEntry(shiftedNames[index], rounds.sumOf { it.points }, details(rounds))
        }
    }

    /** Merge starters into a table. Earned scores keep their places above starters with the same score. */
    fun addStarters(entries: List<HighScoreEntry>, starters: List<HighScoreEntry>): List<HighScoreEntry> =
        (entries + starters).sortedByDescending { it.score }.take(MAX_ENTRIES)

    /** Refresh only the complete original preset table; preserve every table containing earned scores. */
    fun refreshStarters(entries: List<HighScoreEntry>, names: List<String>): List<HighScoreEntry> {
        val previous = previousStarterTemplates.mapIndexed { index, entry -> entry.copy(name = names[index]) }
        return if (entries == previous) starterEntries(names) else entries
    }

    fun insert(entries: List<HighScoreEntry>, name: String, score: Int, details: String = ""): List<HighScoreEntry> {
        val cleanName = limitPlayerName(name.trim()).trimEnd()
        if (cleanName.isEmpty() || score < 0) return entries.sortedByDescending { it.score }.take(MAX_ENTRIES)
        return (entries + HighScoreEntry(cleanName, score, details)).sortedByDescending { it.score }.take(MAX_ENTRIES)
    }

    // A tie with tenth place does not enter, because insert keeps the earlier entry ahead of a tie.
    fun qualifies(entries: List<HighScoreEntry>, score: Int): Boolean =
        entries.size < MAX_ENTRIES || score > entries.minOf { it.score }

    /** Each player earns a leaderboard entry from their own completed set of rounds. */
    fun completedPlayerEntries(state: GameState): List<HighScoreEntry> =
        state.players.mapIndexedNotNull { index, name ->
            val rounds = state.resultsForPlayer(index)
            val isFinished = if (state.isAllYouCanDraw) state.areAllTurnsFinished else rounds.size == state.totalRounds
            if (name.isBlank() || !isFinished) {
                null
            } else {
                HighScoreEntry(name, rounds.sumOf { it.points }, details(rounds))
            }
        }

    fun details(rounds: List<RoundResult>): String {
        val models =
            rounds
                .map { it.model }
                .distinct()
                .joinToString(" / ") { model ->
                    when (model) {
                        DrawingDifficulty.EASY -> "Easy"
                        DrawingDifficulty.MEDIUM -> "Medium"
                        DrawingDifficulty.HARD -> "Difficult"
                    }
                }
        val times =
            rounds
                .map { it.timeLimitMs }
                .distinct()
                .joinToString(" / ") {
                    BigDecimal.valueOf(it, 3).stripTrailingZeros().toPlainString()
                }
        return "$models · $times s · ${rounds.sumOf { it.points }} game pts"
    }
}

internal class HighScoreRepository(context: Context, private val streakDifficulty: DrawingDifficulty? = null) {

    private val preferences =
        context.applicationContext.getSharedPreferences(
            streakDifficulty?.let { "high_scores_all_you_can_draw_${it.preferenceKey}" } ?: PREFERENCES_NAME,
            0,
        )
    private val legacyPreferences = context.applicationContext.getSharedPreferences("high_scores", 0)
    private val starterNames = context.resources.getStringArray(R.array.high_score_starter_names).toList()

    fun load(): List<HighScoreEntry> {
        if (streakDifficulty != null) return loadStreak(streakDifficulty)
        if (!preferences.getBoolean("initialized", false)) {
            save(HighScoreTable.starterEntries(starterNames))
        }
        val entries = readEntries(preferences)
        val refreshed = HighScoreTable.refreshStarters(entries, starterNames)
        if (refreshed != entries) save(refreshed)
        return refreshed
    }

    // Streak tables get their starters once, including tables saved by versions without starters.
    private fun loadStreak(model: DrawingDifficulty): List<HighScoreEntry> {
        val entries = readEntries(preferences)
        if (preferences.getBoolean(STREAK_STARTERS_KEY, false)) return entries
        return HighScoreTable.addStarters(entries, HighScoreTable.streakStarterEntries(starterNames, model))
            .also(::save)
    }

    /** Read the original scoring table without migrating, replacing, or deleting its entries. */
    fun loadLegacy(): List<HighScoreEntry> =
        if (streakDifficulty == null) readEntries(legacyPreferences) else emptyList()

    private fun readEntries(source: SharedPreferences): List<HighScoreEntry> =
        (0 until HighScoreTable.MAX_ENTRIES)
            .mapNotNull { index ->
                source.getString("name_$index", null)?.let { name ->
                    HighScoreEntry(
                        name,
                        source.getInt("score_$index", 0),
                        source.getString("details_$index", "").orEmpty(),
                    )
                }
            }
            .sortedByDescending { it.score }

    fun submit(name: String, score: Int, details: String): List<HighScoreEntry> =
        HighScoreTable.insert(entries = load(), name = name, score = score, details = details).also(::save)

    /** A restored final result must not award the same completed session a second time. */
    fun submitCompleted(state: GameState): List<HighScoreEntry> {
        var entries = load()
        val key = state.localSessionId.ifEmpty { "session:${state.sessionId}" }
        if (preferences.getString(COMPLETED_SESSION_KEY, null) == key) return entries
        HighScoreTable.completedPlayerEntries(state).forEach { entry ->
            if (HighScoreTable.qualifies(entries, entry.score)) {
                entries =
                    HighScoreTable.insert(
                        entries = entries,
                        name = entry.name,
                        score = entry.score,
                        details = entry.details,
                    )
            }
        }
        save(entries, key)
        return entries
    }

    private fun save(
        entries: List<HighScoreEntry>,
        session: String? = preferences.getString(COMPLETED_SESSION_KEY, null),
    ) {
        preferences.edit(commit = true) {
            clear()
            putString(COMPLETED_SESSION_KEY, session)
            putBoolean("initialized", true)
            if (streakDifficulty != null) putBoolean(STREAK_STARTERS_KEY, true)
            entries.take(HighScoreTable.MAX_ENTRIES).forEachIndexed { index, entry ->
                putString("name_$index", entry.name)
                putInt("score_$index", entry.score)
                putString("details_$index", entry.details)
            }
        }
    }

    companion object {
        private const val COMPLETED_SESSION_KEY = "completed_session"
        const val PREFERENCES_NAME = "high_scores_time_v1"
        const val STREAK_STARTERS_KEY = "streak_starters"
    }
}
