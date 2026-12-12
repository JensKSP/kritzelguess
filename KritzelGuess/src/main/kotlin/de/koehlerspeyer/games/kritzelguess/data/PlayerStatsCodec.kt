/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.data

import de.koehlerspeyer.games.kritzelguess.game.Badge
import de.koehlerspeyer.games.kritzelguess.game.BadgeLevel
import de.koehlerspeyer.games.kritzelguess.game.DrawingTally
import de.koehlerspeyer.games.kritzelguess.game.GameFormat
import de.koehlerspeyer.games.kritzelguess.game.GameKey
import de.koehlerspeyer.games.kritzelguess.game.GameMode
import de.koehlerspeyer.games.kritzelguess.game.GameTally
import de.koehlerspeyer.games.kritzelguess.game.PlayMode
import de.koehlerspeyer.games.kritzelguess.game.PlayerStats
import de.koehlerspeyer.games.kritzelguess.game.RoundKey
import de.koehlerspeyer.games.kritzelguess.game.RoundTally
import de.koehlerspeyer.games.kritzelguess.game.StatsEvent
import de.koehlerspeyer.games.kritzelguess.ml.DrawingDifficulty

/**
 * Plain-text form of [PlayerStats]: a version header, then one space-separated line per tally, event, badge, unseen
 * badge level and recorded game key. Free text (drawing IDs, keys) ends its line. Unknown or damaged lines are skipped,
 * so a future field never erases the rest.
 */
internal object PlayerStatsCodec {
    private const val HEADER = "kritzelguess-player-stats 1"
    private const val ROUND = "r"
    private const val GAME = "g"
    private const val DRAWING = "d"
    private const val EVENT = "e"
    private const val BADGE = "b"
    private const val UNSEEN = "u"
    private const val KEY = "k"

    private val String.isSingleLine: Boolean
        get() = isNotEmpty() && none { it == '\n' || it == '\r' }

    fun encode(stats: PlayerStats): String = buildList {
        add(HEADER)
        stats.rounds.forEach { (key, tally) -> add(roundLine(key, tally)) }
        stats.games.forEach { (key, tally) -> add(gameLine(key, tally)) }
        stats.drawings
            .filterKeys { it.isSingleLine }
            .forEach { (id, tally) ->
                add(line(DRAWING, tally.difficulty, tally.drawn, tally.recognized, tally.fastestMs, id))
            }
        stats.events.forEach { (event, count) -> add(line(EVENT, event, count)) }
        stats.badges.forEach { (badge, level) -> add(line(BADGE, badge, level)) }
        stats.unseen.forEach { add(line(UNSEEN, it.badge, it.level)) }
        stats.recordedKeys.filter { it.isSingleLine }.forEach { add(line(KEY, it)) }
    }
        .joinToString(separator = "\n")

    fun decode(text: String): PlayerStats {
        val lines = text.lines()
        if (lines.first() != HEADER) return PlayerStats()
        return lines.drop(1).fold(PlayerStats()) { stats, line ->
            val reader = FieldReader(line)
            val updated =
                when (line.substringBefore(' ')) {
                    ROUND -> stats.withRound(reader)
                    GAME -> stats.withGame(reader)
                    DRAWING -> stats.withDrawing(reader)
                    EVENT -> stats.copy(events = stats.events + (reader.enum(StatsEvent.entries) to reader.int()))
                    BADGE -> stats.copy(badges = stats.badges + (reader.enum(Badge.entries) to reader.int()))
                    UNSEEN -> stats.copy(unseen = stats.unseen + BadgeLevel(reader.enum(Badge.entries), reader.int()))
                    KEY -> stats.copy(recordedKeys = stats.recordedKeys + reader.rest())
                    else -> null
                }
            updated?.takeIf { reader.isValid } ?: stats
        }
    }

    private fun roundLine(key: RoundKey, tally: RoundTally): String =
        with(tally) {
            line(
                ROUND,
                key.mode,
                key.format,
                key.difficulty,
                rounds,
                recognized,
                timedOut,
                skipped,
                writingDetected,
                leftEarly,
                recognitionTotalMs,
                fastestMs,
                slowestMs,
            )
        }

    private fun gameLine(key: GameKey, tally: GameTally): String =
        with(tally) {
            line(
                GAME,
                key.mode,
                key.format,
                key.gameMode,
                finished,
                endedEarly,
                wins,
                perfect,
                recognized,
                scoreTotal,
                bestScore,
                worstScore,
                bestStreak,
                streakTotal,
            )
        }

    private fun PlayerStats.withRound(reader: FieldReader): PlayerStats {
        val key = RoundKey(reader.enum(PlayMode.entries), reader.enum(GameFormat.entries), reader.difficulty())
        val tally =
            RoundTally(
                rounds = reader.int(),
                recognized = reader.int(),
                timedOut = reader.int(),
                skipped = reader.int(),
                writingDetected = reader.int(),
                leftEarly = reader.int(),
                recognitionTotalMs = reader.long(),
                fastestMs = reader.optionalLong(),
                slowestMs = reader.optionalLong(),
            )
        return copy(rounds = rounds + (key to tally))
    }

    private fun PlayerStats.withGame(reader: FieldReader): PlayerStats {
        val key = GameKey(reader.enum(PlayMode.entries), reader.enum(GameFormat.entries), reader.enum(GameMode.entries))
        val tally =
            GameTally(
                finished = reader.int(),
                endedEarly = reader.int(),
                wins = reader.int(),
                perfect = reader.int(),
                recognized = reader.int(),
                scoreTotal = reader.long(),
                bestScore = reader.optionalLong()?.toInt(),
                worstScore = reader.optionalLong()?.toInt(),
                bestStreak = reader.int(),
                streakTotal = reader.int(),
            )
        return copy(games = games + (key to tally))
    }

    private fun PlayerStats.withDrawing(reader: FieldReader): PlayerStats {
        val tally =
            DrawingTally(
                difficulty = reader.difficulty(),
                drawn = reader.int(),
                recognized = reader.int(),
                fastestMs = reader.optionalLong(),
            )
        return copy(drawings = drawings + (reader.rest() to tally))
    }

    private fun FieldReader.difficulty(): DrawingDifficulty = enum(DrawingDifficulty.entries)

    private fun line(vararg fields: Any?): String = fields.joinToString(separator = " ") { it?.toString() ?: NONE }
}

private const val NONE = "-"

/** Reads one line's fields after its type; a missing or malformed field marks the whole line invalid. */
private class FieldReader(line: String) {
    private val fields = line.split(' ')
    private var next = 1

    var isValid = true
        private set

    fun int(): Int = take()?.toIntOrNull() ?: invalid(0)

    fun long(): Long = take()?.toLongOrNull() ?: invalid(0L)

    fun optionalLong(): Long? = take().let { if (it == NONE) null else it?.toLongOrNull() ?: invalid(null) }

    fun <T : Enum<T>> enum(entries: List<T>): T =
        take()?.let { name -> entries.firstOrNull { it.name == name } } ?: invalid(entries.first())

    /** The remaining text, which may contain spaces. */
    fun rest(): String = fields.drop(next).joinToString(separator = " ").also { if (it.isEmpty()) isValid = false }

    private fun take(): String? = fields.getOrNull(next++)

    private fun <T> invalid(fallback: T): T {
        isValid = false
        return fallback
    }
}
