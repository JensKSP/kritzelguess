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
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalResources
import de.koehlerspeyer.games.kritzelguess.R
import de.koehlerspeyer.games.kritzelguess.game.GameState
import de.koehlerspeyer.games.kritzelguess.game.GuessAttempt
import de.koehlerspeyer.games.kritzelguess.game.PHOTO_FINISH_MS
import de.koehlerspeyer.games.kritzelguess.game.RoundOutcome
import de.koehlerspeyer.games.kritzelguess.game.RoundResult
import java.time.LocalTime
import java.util.Locale
import kotlin.random.Random

// Scores are uncalibrated; about two in five wrong guesses on clean reference pictures reach this.
private const val SURE_CONFIDENCE = .5f
private const val MANY_GUESSES = 3
private const val NOON = 12
private const val WHITE_SAUSAGES = "white_sausages_in_tureen"

// About what one line beside the robot holds in the narrow side panel, in letters of the smallest size.
private const val REMARK_LINE_LENGTH = 40

// From here on, Unicode holds Chinese, Japanese and Korean characters, each as wide as two letters. A line may break
// after each of them, in other scripts only after a space.
private val WORD = Regex("""[\u2E80-\uFFFF]\s*|[^\s\u2E80-\uFFFF]+\s*""")

/** Whether [text] fits the two lines under a recognized drawing. Long doodle names make a line skip its turn there. */
internal fun isShortRemark(text: String): Boolean {
    var lines = 1
    var used = 0
    WORD.findAll(text).forEach { word ->
        if (used + length(word.value.trimEnd()) > REMARK_LINE_LENGTH) {
            lines++
            used = 0
        }
        used += length(word.value)
    }
    return lines <= 2
}

private fun length(text: String): Int = text.length + text.count { it >= '\u2E80' }

/** What a round gives the robot to joke about. robot_lines.xml explains what the lines of a mood may mention. */
internal enum class RobotMood(@get:ArrayRes val lines: Int) {
    FIRST_GUESS(R.array.robot_first_guess),
    LATE(R.array.robot_late),
    AGAIN(R.array.robot_again),
    MANY_WRONG(R.array.robot_many_wrong),
    SURE_WRONG(R.array.robot_sure_wrong),
    WRONG(R.array.robot_wrong),
    MISSED(R.array.robot_missed),
    MISSED_MANY(R.array.robot_missed_many),
    MISSED_SILENT(R.array.robot_missed_silent),
    SKIPPED(R.array.robot_skipped),
    SKIPPED_SILENT(R.array.robot_skipped_silent),
    WRITING(R.array.robot_writing),
}

internal val LocalRobotHour = staticCompositionLocalOf<() -> Int> { { LocalTime.now().hour } }

/** The robot speaks once a round is over, about its own guesses and never about the drawing. */
@Composable
internal fun roundRemark(state: GameState): String {
    val resources = LocalResources.current
    val names = rememberDoodleNames()
    val currentHour = LocalRobotHour.current
    return remember(resources, names, state.roundResults, state.localSessionId, currentHour) {
        val hour = currentHour()
        val lines = RobotMood.entries.associateWith { resources.getStringArray(it.lines).asList() }
        RobotRemarks(
                lines = lines::getValue,
                word = { round -> wordLine(round, hour)?.let(resources::getString) },
                name = names::displayName,
                // Saved with the game, so a restored one still knows which lines it has told.
                seed = state.localSessionId.hashCode().toLong(),
            )
            .onLastOf(state.roundResults)
    }
}

/** A few drawings get a remark of their own. White sausages are only a scandal after the noon bells. */
@StringRes
internal fun wordLine(round: RoundResult, hour: Int): Int? =
    when {
        round.outcome == RoundOutcome.WRITING_DETECTED -> null
        round.target == WHITE_SAUSAGES && hour < NOON -> null
        else -> WORD_LINES[round.target]
    }

/** Picks the remarks of one game from its [lines], with the doodles called by their [name]. */
internal class RobotRemarks(
    private val lines: (RobotMood) -> List<String>,
    private val word: (RoundResult) -> String?,
    private val name: (String) -> String,
    private val seed: Long,
) {
    private data class Remark(val line: String, val text: String)

    /** Works out the earlier remarks again, so that a line only returns once every other one has had its turn. */
    fun onLastOf(rounds: List<RoundResult>): String {
        val toldInRound = mutableMapOf<String, Int>()
        val earlierLabels = mutableSetOf<String>()
        var latest = ""
        rounds.forEachIndexed { index, round ->
            val wrong = round.wrongGuesses()
            val repeated = wrong.lastOrNull { it.label in earlierLabels }
            val remarks = remarks(round = round, wrong = wrong, repeated = repeated, random = Random(seed + index))
            // Only a recognized drawing leaves the robot this little room; the other results wrap freely.
            val isShort = round.outcome == RoundOutcome.RECOGNIZED
            val fitting = remarks.filter { !isShort || isShortRemark(it.text) }
            val remark = fitting.ifEmpty { remarks }.minBy { toldInRound[it.line] ?: -1 }
            toldInRound[remark.line] = index
            wrong.mapTo(earlierLabels) { it.label }
            latest = remark.text
        }
        return latest
    }

    // The most telling ones first.
    private fun remarks(
        round: RoundResult,
        wrong: List<GuessAttempt>,
        repeated: GuessAttempt?,
        random: Random,
    ): List<Remark> {
        val own = listOfNotNull(word(round)).map { Remark(line = it, text = it) }
        return own +
            robotMoods(round, isRepeating = repeated != null).flatMap { moods ->
                moods
                    .flatMap { mood ->
                        val guess = if (mood == RobotMood.AGAIN) repeated else mood.guess(wrong)
                        lines(mood).map { line -> Remark(line = line, text = fill(line, round, guess)) }
                    }
                    .shuffled(random)
            }
    }

    private fun fill(line: String, round: RoundResult, guess: GuessAttempt?): String {
        val latest = round.wrongGuesses().takeLast(MANY_GUESSES).map { name(it.label) }
        return line.format(
            Locale.ROOT,
            name(round.target),
            guess?.let { name(it.label) },
            guess?.let { (it.confidence * CONFIDENCE_PERCENT_SCALE).toInt() },
            *Array(MANY_GUESSES) { latest.getOrNull(it) },
        )
    }
}

/** The moods that fit a round, the most telling group first. The lines of one group are shuffled together. */
internal fun robotMoods(round: RoundResult, isRepeating: Boolean): List<List<RobotMood>> {
    val wrong = round.wrongGuesses()
    val again = listOfNotNull(RobotMood.AGAIN.takeIf { isRepeating })
    return when (round.outcome) {
        RoundOutcome.WRITING_DETECTED -> listOf(listOf(RobotMood.WRITING))
        RoundOutcome.SKIPPED ->
            listOf(if (wrong.isEmpty()) listOf(RobotMood.SKIPPED_SILENT) else again + RobotMood.SKIPPED)
        RoundOutcome.TIMED_OUT -> listOf(again + missedMoods(wrong))
        RoundOutcome.RECOGNIZED -> recognizedMoods(round, wrong, again)
    }
}

private fun missedMoods(wrong: List<GuessAttempt>): List<RobotMood> =
    if (wrong.isEmpty()) {
        listOf(RobotMood.MISSED_SILENT)
    } else {
        listOfNotNull(RobotMood.MISSED, RobotMood.MISSED_MANY.takeIf { wrong.size >= MANY_GUESSES })
    }

private fun recognizedMoods(
    round: RoundResult,
    wrong: List<GuessAttempt>,
    again: List<RobotMood>,
): List<List<RobotMood>> {
    val isLate = round.timeLimitMs - round.elapsedMilliseconds <= PHOTO_FINISH_MS
    val isSure = wrong.any { it.confidence >= SURE_CONFIDENCE }
    val misses =
        listOfNotNull(
            RobotMood.MANY_WRONG.takeIf { wrong.size >= MANY_GUESSES },
            RobotMood.SURE_WRONG.takeIf { isSure },
        )
    return listOf(
        listOfNotNull(RobotMood.LATE.takeIf { isLate }),
        again + misses,
        listOf(if (wrong.isEmpty()) RobotMood.FIRST_GUESS else RobotMood.WRONG),
    )
}

// After a find the robot thinks of its last miss, otherwise of the one it believed in most.
private fun RobotMood.guess(wrong: List<GuessAttempt>): GuessAttempt? =
    if (this == RobotMood.WRONG) wrong.lastOrNull() else wrong.maxByOrNull { it.confidence }

private fun RoundResult.wrongGuesses(): List<GuessAttempt> =
    if (outcome == RoundOutcome.RECOGNIZED) guessHistory.dropLast(1) else guessHistory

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
