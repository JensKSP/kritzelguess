/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui

import androidx.annotation.ArrayRes
import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import de.koehlerspeyer.games.kritzelguess.R
import de.koehlerspeyer.games.kritzelguess.game.GameState
import de.koehlerspeyer.games.kritzelguess.game.GuessAttempt
import de.koehlerspeyer.games.kritzelguess.game.PHOTO_FINISH_MS
import de.koehlerspeyer.games.kritzelguess.game.RoundOutcome
import de.koehlerspeyer.games.kritzelguess.game.RoundResult
import java.time.LocalTime
import kotlin.random.Random

// Scores are uncalibrated; about two in five wrong guesses on clean reference pictures reach this.
private const val SURE_CONFIDENCE = .5f
private const val MANY_GUESSES = 5
private const val NOON = 12
private const val FIRST_TURNS = 60L
private const val WHITE_SAUSAGES = "white_sausages_in_tureen"

// The app starts at a different line each time; within one run the lines take turns.
private val firstTurn = Random.nextLong(FIRST_TURNS)

/**
 * The robot in the felt hat grumbles in Bavarian, always about itself and never about the drawing. Every mood has its
 * own lines in robot_lines.xml.
 */
internal enum class RobotMood(@get:ArrayRes val lines: Int) {
    WAITING(R.array.robot_waiting),
    UNSURE(R.array.robot_unsure),
    SURE(R.array.robot_sure),
    MANY_GUESSES_WRONG(R.array.robot_many_guesses),
    RECOGNIZED(R.array.robot_recognized),
    RECOGNIZED_FAST(R.array.robot_recognized_fast),
    RECOGNIZED_LATE(R.array.robot_recognized_late),
    TIMED_OUT(R.array.robot_timed_out),
    SKIPPED(R.array.robot_skipped),
    WRITING(R.array.robot_writing),
}

/** A wrong guess the robot was sure about is the funniest one, so it wins over a long row of misses. */
internal fun wrongGuessMood(guesses: List<GuessAttempt>): RobotMood =
    when {
        guesses.isNotEmpty() && guesses.last().confidence >= SURE_CONFIDENCE -> RobotMood.SURE
        guesses.size >= MANY_GUESSES -> RobotMood.MANY_GUESSES_WRONG
        else -> RobotMood.UNSURE
    }

/** Fast and late follow the rules of the Lightning and Photo Finish badges. */
internal fun resultMood(result: RoundResult): RobotMood {
    val secondCheckMs = result.model.defaultFirstGuessDelayMs + result.model.defaultGuessIntervalMs
    return when (result.outcome) {
        RoundOutcome.TIMED_OUT -> RobotMood.TIMED_OUT
        RoundOutcome.SKIPPED -> RobotMood.SKIPPED
        RoundOutcome.WRITING_DETECTED -> RobotMood.WRITING
        RoundOutcome.RECOGNIZED ->
            when {
                result.elapsedMilliseconds < secondCheckMs -> RobotMood.RECOGNIZED_FAST
                result.timeLimitMs - result.elapsedMilliseconds <= PHOTO_FINISH_MS -> RobotMood.RECOGNIZED_LATE
                else -> RobotMood.RECOGNIZED
            }
    }
}

/** A few drawings get a remark of their own. White sausages are only a scandal after the noon bells. */
@StringRes
internal fun wordLine(result: RoundResult, hour: Int): Int? =
    when {
        result.outcome == RoundOutcome.WRITING_DETECTED -> null
        result.target == WHITE_SAUSAGES && hour < NOON -> null
        else -> WORD_LINES[result.target]
    }

/** Lines take turns, so the robot never repeats itself twice in a row. */
internal fun <T> List<T>.lineFor(turn: Long): T = this[turn.mod(size)]

/** How many guesses this game has seen, so a new round carries on with the next line. */
internal val GameState.guessTurn: Long
    get() = sessionId + roundResults.sumOf { it.guessHistory.size } + guessHistory.size

@Composable internal fun waitingLine(state: GameState): String = robotLine(RobotMood.WAITING, state.roundId)

@Composable
internal fun wrongGuessLine(state: GameState): String = robotLine(wrongGuessMood(state.guessHistory), state.guessTurn)

@Composable
internal fun resultLine(state: GameState, result: RoundResult): String {
    // Kept while the result is open, so the remark does not change at noon.
    val ownLine = remember(result) { wordLine(result, LocalTime.now().hour) }
    return if (ownLine != null) {
        stringResource(ownLine)
    } else {
        robotLine(resultMood(result), state.sessionId + state.roundResults.size)
    }
}

@Composable
private fun robotLine(mood: RobotMood, turn: Long): String =
    stringArrayResource(mood.lines).asList().lineFor(firstTurn + turn)

internal val WORD_LINES: Map<String, Int> =
    mapOf(
        "robot" to R.string.robot_word_robot,
        WHITE_SAUSAGES to R.string.robot_word_white_sausages,
        "wolpertinger" to R.string.robot_word_wolpertinger,
        "bavarian_hat" to R.string.robot_word_hat,
        "lederhosen" to R.string.robot_word_lederhosen,
        "garden_gnome" to R.string.robot_word_gnome,
        "cuckoo_clock" to R.string.robot_word_cuckoo_clock,
        "marmot" to R.string.robot_word_marmot,
        "bobblehead_dachshund" to R.string.robot_word_dachshund,
        "snail" to R.string.robot_word_snail,
        "toilet" to R.string.robot_word_toilet,
        "potato" to R.string.robot_word_potato,
    )
