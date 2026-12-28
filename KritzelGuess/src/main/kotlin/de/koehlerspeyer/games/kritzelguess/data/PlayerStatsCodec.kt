/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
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
import de.koehlerspeyer.games.kritzelguess.game.JourneyTally
import de.koehlerspeyer.games.kritzelguess.game.PlayMode
import de.koehlerspeyer.games.kritzelguess.game.PlayerStats
import de.koehlerspeyer.games.kritzelguess.game.RoundKey
import de.koehlerspeyer.games.kritzelguess.game.RoundTally
import de.koehlerspeyer.games.kritzelguess.game.StatsEvent
import de.koehlerspeyer.games.kritzelguess.ml.DrawingDifficulty

/**
 * Plain-text form of [PlayerStats]: a version header, then one space-separated line per tally, event, journey result,
 * badge, unseen badge level and recorded game key. Free text (drawing IDs, keys) ends its line. Unknown or damaged
 * lines are skipped, so a future field never erases the rest.
 */
internal object PlayerStatsCodec {
    private const val HEADER = "kritzelguess-player-stats 1"
    private const val ROUND = "r"
    private const val GAME = "g"
    private const val DRAWING = "d"
    private const val EVENT = "e"
    private const val STARS = "s"
    private const val FINISHED_STOP = "f"
    private const val GOLDEN_STOP = "a"
    private const val BADGE = "b"
    private const val UNSEEN = "u"
    private const val KEY = "k"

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
        stats.journey.mostStars.takeIf { it > 0 }?.let { add(line(STARS, it)) }
        stats.journey.finishedStops.forEach { add(line(FINISHED_STOP, it)) }
        stats.journey.goldenStops.forEach { add(line(GOLDEN_STOP, it)) }
        stats.badges.forEach { (badge, level) -> add(line(BADGE, badge, level)) }
        stats.unseen.forEach { add(line(UNSEEN, it.badge, it.level, it.previous)) }
        stats.recordedKeys.filter { it.isSingleLine }.forEach { add(line(KEY, it)) }
    }
        .joinToString(separator = "\n")

    fun decode(text: String): PlayerStats {
        val lines = text.lines()
        if (lines.first() != HEADER) return PlayerStats()
        val decoded = DecodedStats()
        lines.drop(1).forEach { decoded.add(it) }
        return decoded.toStats()
    }

    private fun DecodedStats.add(line: String) {
        val reader = FieldReader(line)
        when (line.substringBefore(' ')) {
            ROUND -> reader.keep(rounds, reader.roundKey(), reader.roundTally())
            GAME -> reader.keep(games, reader.gameKey(), reader.gameTally())
            DRAWING -> reader.keepDrawing(drawings)
            EVENT -> reader.keep(events, reader.enum(StatsEvent.entries), reader.int())
            STARS -> reader.keep(mostStars, reader.int())
            FINISHED_STOP -> reader.keep(finishedStops, reader.rest())
            GOLDEN_STOP -> reader.keep(goldenStops, reader.rest())
            BADGE -> reader.keep(badges, reader.enum(Badge.entries), reader.int())
            UNSEEN -> reader.keepUnseen(unseen)
            KEY -> reader.keep(recordedKeys, reader.rest())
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

    private fun line(vararg fields: Any?): String = fields.joinToString(separator = " ") { it?.toString() ?: NONE }
}

/** Marks an empty optional field. */
internal const val NONE = "-"

/** Text that fits one line of a line-based store. */
internal val String.isSingleLine: Boolean
    get() = isNotEmpty() && none { it == '\n' || it == '\r' }

private fun FieldReader.roundKey() = RoundKey(enum(PlayMode.entries), optionalEnum(GameFormat.entries), difficulty())

private fun FieldReader.roundTally() =
    RoundTally(
        rounds = int(),
        recognized = int(),
        timedOut = int(),
        skipped = int(),
        writingDetected = int(),
        leftEarly = int(),
        recognitionTotalMs = long(),
        fastestMs = optionalLong(),
        slowestMs = optionalLong(),
    )

private fun FieldReader.gameKey() = GameKey(enum(PlayMode.entries), enum(GameFormat.entries), enum(GameMode.entries))

private fun FieldReader.gameTally() =
    GameTally(
        finished = int(),
        endedEarly = int(),
        wins = int(),
        perfect = int(),
        recognized = int(),
        scoreTotal = long(),
        bestScore = optionalLong()?.toInt(),
        worstScore = optionalLong()?.toInt(),
        bestStreak = int(),
        streakTotal = int(),
    )

private fun FieldReader.drawingTally() =
    DrawingTally(
        difficulty = difficulty(),
        drawn = int(),
        recognized = int(),
        fastestMs = optionalLong(),
    )

private fun FieldReader.difficulty(): DrawingDifficulty = enum(DrawingDifficulty.entries)

// The drawing ID ends its line, after the tally fields.
private fun FieldReader.keepDrawing(drawings: MutableMap<String, DrawingTally>) {
    val tally = drawingTally()
    keep(drawings, rest(), tally)
}

// A level the badge does not have, as in a damaged file, is dropped: the ceremony looks up the goal of every level.
// Lines without the previous level come from versions without a ceremony, which never showed a pin: each is new.
private fun FieldReader.keepUnseen(unseen: MutableList<BadgeLevel>) {
    val badge = enum(Badge.entries)
    val level = int()
    val previous = optionalInt() ?: 0
    if (level in 1..badge.goals.size && previous in 0..<level) {
        keep(unseen, BadgeLevel(badge = badge, level = level, previous = previous))
    }
}

/** Collects decoded lines in place; building the maps by copying would make loading quadratic. */
private class DecodedStats {
    val rounds = mutableMapOf<RoundKey, RoundTally>()
    val games = mutableMapOf<GameKey, GameTally>()
    val drawings = mutableMapOf<String, DrawingTally>()
    val events = mutableMapOf<StatsEvent, Int>()
    val mostStars = mutableListOf<Int>()
    val finishedStops = mutableListOf<String>()
    val goldenStops = mutableListOf<String>()
    val badges = mutableMapOf<Badge, Int>()
    val unseen = mutableListOf<BadgeLevel>()
    val recordedKeys = mutableListOf<String>()

    fun toStats() =
        PlayerStats(
            rounds = rounds.toMap(),
            games = games.toMap(),
            drawings = drawings.toMap(),
            events = events.toMap(),
            journey =
                JourneyTally(
                    mostStars = mostStars.maxOrNull() ?: 0,
                    finishedStops = finishedStops.toSet(),
                    goldenStops = goldenStops.toSet(),
                ),
            badges = badges.toMap(),
            unseen = unseen.toList(),
            recordedKeys = recordedKeys.toList(),
        )
}

/** Reads one line's fields after its type; a missing or malformed field marks the whole line invalid. */
internal class FieldReader(line: String) {
    private val fields = line.split(' ')
    private var next = 1

    var isValid = true
        private set

    fun int(): Int = take()?.toIntOrNull() ?: invalid(0)

    fun long(): Long = take()?.toLongOrNull() ?: invalid(0L)

    /** A field that a later version added: missing gives null, while a malformed one marks the line invalid. */
    fun optionalInt(): Int? = take()?.let { it.toIntOrNull() ?: invalid(null) }

    fun optionalLong(): Long? = take().let { if (it == NONE) null else it?.toLongOrNull() ?: invalid(null) }

    fun <T : Enum<T>> enum(entries: List<T>): T =
        take()?.let { name -> entries.firstOrNull { it.name == name } } ?: invalid(entries.first())

    fun <T : Enum<T>> optionalEnum(entries: List<T>): T? =
        take().let { name -> if (name == NONE) null else entries.firstOrNull { it.name == name } ?: invalid(null) }

    /** The remaining text, which may contain spaces. */
    fun rest(): String = fields.drop(next).joinToString(separator = " ").also { if (it.isEmpty()) isValid = false }

    // Each keep stores its entry only when every field of the line was read cleanly.
    fun <K, V> keep(map: MutableMap<K, V>, key: K, value: V) {
        if (isValid) map[key] = value
    }

    fun <T> keep(list: MutableList<T>, value: T) {
        if (isValid) list += value
    }

    private fun take(): String? = fields.getOrNull(next++)

    private fun <T> invalid(fallback: T): T {
        isValid = false
        return fallback
    }
}
