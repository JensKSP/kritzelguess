/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.data

import android.content.Context
import androidx.core.content.edit
import de.koehlerspeyer.games.kritzelguess.game.GameFormat
import de.koehlerspeyer.games.kritzelguess.game.GameMode
import de.koehlerspeyer.games.kritzelguess.game.PlayedRound
import de.koehlerspeyer.games.kritzelguess.game.StatsOutcome
import de.koehlerspeyer.games.kritzelguess.game.multiplayer.MatchRounds
import de.koehlerspeyer.games.kritzelguess.game.multiplayer.MatchRoundsStore
import de.koehlerspeyer.games.kritzelguess.ml.DrawingDifficulty

/** The collected rounds of the nearby match in progress, next to Player 1's statistics. */
internal class MatchRoundsRepository(context: Context) : MatchRoundsStore {
    private val preferences =
        context.applicationContext.getSharedPreferences(PlayerStatsRepository.PREFERENCES_NAME, Context.MODE_PRIVATE)

    override val recordedMatchId: String?
        get() = preferences.getString(RECORDED_KEY, null)

    override fun load(): MatchRounds? = MatchRoundsCodec.decode(preferences.getString(ROUNDS_KEY, null).orEmpty())

    override fun save(rounds: MatchRounds) {
        val text = MatchRoundsCodec.encode(rounds)
        preferences.edit { if (text == null) remove(ROUNDS_KEY) else putString(ROUNDS_KEY, text) }
    }

    override fun markRecorded(matchId: String) {
        preferences.edit {
            remove(ROUNDS_KEY)
            putString(RECORDED_KEY, matchId)
        }
    }

    private companion object {
        const val ROUNDS_KEY = "nearby_match"
        const val RECORDED_KEY = "recorded_nearby_match"
    }
}

/**
 * Plain-text form of [MatchRounds]: a version header, the match line `m finishedRounds isLast isFinished score rank
 * format mode players matchId`, then one line `p number difficulty outcome elapsedMs timeLimitMs targetId` per round.
 * IDs come from other devices, so a match ID that would break its line is not stored and such a round is left out.
 * Damaged round lines are skipped.
 */
internal object MatchRoundsCodec {
    private const val HEADER = "kritzelguess-nearby-rounds 1"
    private const val MATCH = "m"
    private const val ROUND = "p"

    fun encode(rounds: MatchRounds): String? {
        val roundLines =
            rounds.played
                .filterValues { it.targetId.isSingleLine }
                .map { (number, round) ->
                    with(round) { line(ROUND, number, difficulty, outcome, elapsedMs, timeLimitMs, targetId) }
                }
        val matchLine =
            with(rounds) {
                val flags = listOf(isLastAfterFirstRound, isFinished).map { if (it) 1 else 0 }
                line(
                    MATCH,
                    finishedRounds,
                    flags[0],
                    flags[1],
                    score,
                    rank ?: NONE,
                    format,
                    gameMode,
                    playerCount,
                    matchId,
                )
            }
        return (listOf(HEADER, matchLine) + roundLines).joinToString(separator = "\n").takeIf {
            rounds.matchId.isSingleLine
        }
    }

    fun decode(text: String): MatchRounds? {
        val lines = text.lines()
        val matchLine = lines.getOrNull(1).orEmpty()
        val reader = FieldReader(matchLine)
        val rounds =
            MatchRounds(
                finishedRounds = reader.int(),
                isLastAfterFirstRound = reader.int() == 1,
                isFinished = reader.int() == 1,
                score = reader.int(),
                rank = reader.optionalLong()?.toInt(),
                format = reader.enum(GameFormat.entries),
                gameMode = reader.enum(GameMode.entries),
                playerCount = reader.int(),
                matchId = reader.rest(),
                played =
                    lines
                        .asSequence()
                        .drop(2)
                        .filter { it.substringBefore(' ') == ROUND }
                        .mapNotNull(::playedRound)
                        .toMap(),
            )
        return rounds.takeIf { lines.first() == HEADER && matchLine.substringBefore(' ') == MATCH && reader.isValid }
    }

    private fun line(vararg fields: Any): String = fields.joinToString(separator = " ")

    // Fields are read in line order; the target ID ends the line.
    private fun playedRound(line: String): Pair<Int, PlayedRound>? {
        val reader = FieldReader(line)
        val number = reader.int()
        val round =
            PlayedRound(
                difficulty = reader.enum(DrawingDifficulty.entries),
                outcome = reader.enum(StatsOutcome.entries),
                elapsedMs = reader.long(),
                timeLimitMs = reader.long(),
                targetId = reader.rest(),
            )
        return (number to round).takeIf { reader.isValid }
    }
}
