/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui

import de.koehlerspeyer.games.kritzelguess.R
import de.koehlerspeyer.games.kritzelguess.game.GuessAttempt
import de.koehlerspeyer.games.kritzelguess.game.RoundOutcome
import de.koehlerspeyer.games.kritzelguess.game.RoundResult
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.w3c.dom.Element

class RobotLinesTest {
    private fun round(
        outcome: RoundOutcome,
        vararg wrong: Pair<String, Float>,
        target: String = "cat",
        elapsedMs: Long = 20_000,
    ): RoundResult {
        val found = listOf(target to .9f).takeIf { outcome == RoundOutcome.RECOGNIZED }.orEmpty()
        return RoundResult(
            target = target,
            elapsedMilliseconds = elapsedMs,
            points = 0,
            outcome = outcome,
            guessHistory =
                (wrong.toList() + found).mapIndexed { index, (label, confidence) ->
                    GuessAttempt(label = label, confidence = confidence, elapsedMilliseconds = index * 3_000L)
                },
        )
    }

    private fun moods(round: RoundResult, isRepeating: Boolean = false) =
        robotMoods(round, isRepeating).filter { it.isNotEmpty() }

    private fun robot(seed: Long = 0, lines: (RobotMood) -> List<String>) =
        RobotRemarks(lines = lines, word = { null }, name = { it.replaceFirstChar(Char::titlecase) }, seed = seed)

    @Test
    fun moodsFollowTheGuesses() {
        val found = RoundOutcome.RECOGNIZED
        assertEquals(listOf(listOf(RobotMood.FIRST_GUESS)), moods(round(found)))
        assertEquals(listOf(listOf(RobotMood.WRONG)), moods(round(found, "dog" to .2f)))
        assertEquals(
            listOf(listOf(RobotMood.SURE_WRONG), listOf(RobotMood.WRONG)),
            moods(round(found, "dog" to .94f, "cup" to .1f)),
        )
        assertEquals(
            listOf(listOf(RobotMood.AGAIN, RobotMood.MANY_WRONG), listOf(RobotMood.WRONG)),
            moods(round(found, "dog" to .2f, "cup" to .1f, "sun" to .3f), isRepeating = true),
        )
        val limitMs = round(found).timeLimitMs
        assertEquals(RobotMood.LATE, moods(round(found, elapsedMs = limitMs - 3_000)).first().single())
        assertFalse(RobotMood.LATE in moods(round(found, elapsedMs = limitMs - 3_001)).flatten())
    }

    @Test
    fun unsolvedRoundsHaveMoods() {
        assertEquals(listOf(listOf(RobotMood.MISSED_SILENT)), moods(round(RoundOutcome.TIMED_OUT)))
        assertEquals(listOf(listOf(RobotMood.MISSED)), moods(round(RoundOutcome.TIMED_OUT, "dog" to .9f)))
        assertEquals(listOf(listOf(RobotMood.SKIPPED_SILENT)), moods(round(RoundOutcome.SKIPPED)))
        assertEquals(listOf(listOf(RobotMood.SKIPPED)), moods(round(RoundOutcome.SKIPPED, "dog" to .9f)))
        assertEquals(listOf(listOf(RobotMood.WRITING)), moods(round(RoundOutcome.WRITING_DETECTED, "dog" to .9f)))
    }

    @Test
    fun remarksNameTheRightGuess() {
        val robot = robot { mood -> listOf("$mood %1\$s %2\$s %3\$d") }
        // The surest miss for a sure one, the last miss otherwise, and never the find itself.
        assertEquals(
            "SURE_WRONG Cat Dog 94",
            robot.onLastOf(listOf(round(RoundOutcome.RECOGNIZED, "dog" to .94f, "cup" to .1f))),
        )
        assertEquals(
            "WRONG Cat Cup 10",
            robot.onLastOf(listOf(round(RoundOutcome.RECOGNIZED, "dog" to .3f, "cup" to .1f))),
        )
        // "Again" is about the guess the robot already missed with in an earlier round.
        val earlier = round(RoundOutcome.SKIPPED, "cup" to .2f)
        assertEquals(
            "AGAIN Cat Cup 10",
            robot.onLastOf(listOf(earlier, round(RoundOutcome.RECOGNIZED, "dog" to .3f, "cup" to .1f))),
        )
    }

    @Test
    fun linesReturnOnlyAfterTheOthers() {
        val robot = robot(seed = 7) { mood -> List(3) { "$mood $it" } }
        val rounds = List(9) { round(RoundOutcome.RECOGNIZED) }
        val told = rounds.indices.map { robot.onLastOf(rounds.take(it + 1)) }
        told.chunked(3).forEach { assertEquals(3, it.toSet().size) }
        told.zipWithNext { first, second -> assertTrue(first != second) }
    }

    @Test
    fun longNamesSkipALine() {
        val robot = robot { mood -> if (mood == RobotMood.SURE_WRONG) listOf("%2\$s".repeat(9)) else listOf("short") }
        val miss = "a long doodle name" to .9f
        assertEquals("short", robot.onLastOf(listOf(round(RoundOutcome.RECOGNIZED, miss))))
        // The dialog after a lost round has room for it.
        val lost = List(2) { round(RoundOutcome.TIMED_OUT, miss) }
        val patient = robot { listOf("%2\$s".repeat(9), "short") }
        val told = lost.indices.map { patient.onLastOf(lost.take(it + 1)) }
        assertEquals(setOf("short", "A long doodle name".repeat(9)), told.toSet())
    }

    @Test
    fun shortRemarksFitTwoLines() {
        assertTrue(isShortRemark("a ".repeat(40)))
        assertFalse(isShortRemark("a ".repeat(41)))
        // Short enough in all, but it cannot break inside the long name.
        assertFalse(isShortRemark("Du malst Flugzeug, ich sag Doppeldeckerflugzeug. Wir sind ein super Team!"))
        assertTrue(isShortRemark("猫".repeat(40)))
        assertFalse(isShortRemark("猫".repeat(41)))
    }

    // Every line in every language, with a real round behind it: no placeholder stays empty.
    @Test
    fun linesOnlyMentionWhatHappened() {
        val wrong = arrayOf("dog" to .94f, "cup" to .6f, "sun" to .3f)
        val few = arrayOf("dog" to .94f)
        File("src/main/res")
            .listFiles { file -> File(file, LINES).exists() }
            .orEmpty()
            .forEach { folder ->
                val arrays = arrays(File(folder, LINES))
                RobotMood.entries.forEach { mood ->
                    val outcome =
                        when {
                            mood == RobotMood.WRITING -> RoundOutcome.WRITING_DETECTED
                            mood.name.startsWith("SKIPPED") -> RoundOutcome.SKIPPED
                            mood.name.startsWith("MISSED") -> RoundOutcome.TIMED_OUT
                            else -> RoundOutcome.RECOGNIZED
                        }
                    val isSilent =
                        mood.name.endsWith("SILENT") || mood == RobotMood.FIRST_GUESS || mood == RobotMood.LATE
                    val guesses =
                        when {
                            isSilent -> emptyArray()
                            mood.name.contains("MANY") -> wrong
                            else -> few
                        }
                    val lines = arrays.getValue("robot_${mood.name.lowercase()}")
                    lines.forEach { line ->
                        val played = round(outcome, *guesses)
                        val text = robot { listOf(line) }.onLastOf(listOf(played))
                        assertFalse("${folder.name} $mood: $text", "null" in text)
                        assertTrue(
                            "${folder.name} $mood: $text",
                            outcome != RoundOutcome.RECOGNIZED || isShortRemark(text),
                        )
                    }
                }
            }
    }

    private fun arrays(file: File): Map<String, List<String>> {
        val nodes =
            DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(file).getElementsByTagName("string-array")
        return (0 until nodes.length).associate { index ->
            val array = nodes.item(index) as Element
            val items = array.getElementsByTagName("item")
            array.getAttribute("name") to (0 until items.length).map { items.item(it).textContent }
        }
    }

    @Test
    fun sausagesShockAfterNoon() {
        val sausages = round(RoundOutcome.RECOGNIZED, target = "white_sausages_in_tureen")
        assertNull(wordLine(sausages, hour = 11))
        assertEquals(R.string.robot_word_white_sausages, wordLine(sausages, hour = 12))
    }

    @Test
    fun lettersGetNoWordRemark() {
        assertEquals(R.string.robot_word_robot, wordLine(round(RoundOutcome.TIMED_OUT, target = "robot"), hour = 9))
        assertNull(wordLine(round(RoundOutcome.WRITING_DETECTED, target = "robot"), hour = 9))
    }

    @Test
    fun wordRemarksMatchTheCatalog() {
        val ids = File("src/main/assets/ml/ids.txt").readLines()
        assertEquals(emptySet<String>(), WORD_LINES.keys - ids.toSet())
    }

    private companion object {
        const val LINES = "robot_lines.xml"
    }
}
