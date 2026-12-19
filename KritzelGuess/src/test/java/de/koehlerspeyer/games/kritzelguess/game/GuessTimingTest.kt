/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.game

import de.koehlerspeyer.games.kritzelguess.ml.DrawingDifficulty
import de.koehlerspeyer.games.kritzelguess.ml.Prediction
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class GuessTimingTest {
    private val reducer = GameReducer(GameConfig(roundDurationMs = 60_000))

    private fun drawing(target: String = "cat") =
        reducer.drawingChanged(
            reducer.startRound(
                reducer.startGame(GameState(isPaused = false, selectedModel = DrawingDifficulty.EASY), target),
                1000,
            ),
            1000,
        )

    private fun analyze(s: GameState, label: String, now: Long) =
        reducer.analysis(
            state = s,
            token = s.token,
            predictions = listOf(Prediction(label, .85f)),
            writingDetected = false,
            now = now,
        )

    @Test
    fun firstGuessAfterFiveSeconds() {
        val pending = analyze(drawing(), "cat", 1200)
        assertTrue(pending.guesses.isEmpty())
        assertEquals(GamePhase.Drawing, pending.phase)
        assertEquals(0, reducer.tick(pending, 5999).guessAttempts)
        val done = reducer.tick(pending, 6000)
        assertEquals(GamePhase.Recognized, done.phase)
        assertEquals(1, done.guessAttempts)
        assertEquals(1, done.guesses.size)
        assertEquals(5000L, done.elapsedMilliseconds)
        assertEquals(917, done.totalScore)
    }

    @Test
    fun updatesRespectGuessInterval() {
        var s = analyze(drawing(), "fish", 6000)
        assertEquals(1, s.guessAttempts)
        repeat(29) { index ->
            val now = 6100L + index * 100
            s = reducer.drawingChanged(s, now)
            s = analyze(s, "cat", now)
            assertEquals(1, s.guessAttempts)
            assertEquals("fish", s.guesses.single().label)
        }
        assertEquals(GamePhase.Drawing, reducer.tick(s, 8999).phase)
        val won = reducer.tick(s, 9000)
        assertEquals(GamePhase.Recognized, won.phase)
        assertEquals(2, won.guessAttempts)
        assertEquals(867, won.totalScore)
    }

    @Test
    fun noCatchUpOrRepeatedInput() {
        val delayed = analyze(drawing(), "fish", 11_000)
        assertEquals(1, delayed.guessAttempts)
        assertEquals(13_000L, delayed.nextGuessAtMs)
        assertEquals(1, reducer.tick(delayed, 50_000).guessAttempts)
        val changed = reducer.drawingChanged(delayed, 12_000)
        val queued = analyze(changed, "cat", 12_000)
        assertEquals(1, reducer.tick(queued, 13_999).guessAttempts)
        assertEquals(2, reducer.tick(queued, 14_000).guessAttempts)
    }

    @Test
    fun labelsNeverRepeat() {
        var state = analyze(drawing(), "fish", 6000)
        assertEquals(listOf("fish"), state.guessHistory.map { it.label })
        state = reducer.drawingChanged(state, 9000)
        state = analyze(state, "fish", 9000)
        assertEquals(listOf("fish"), state.guessHistory.map { it.label })
        assertEquals(1, state.guessAttempts)
        assertEquals(867, state.remainingScore)
    }

    @Test
    fun equivalentLabelsNeverRepeat() {
        listOf(
                "Hot Dog" to listOf("hot-dog", "HOT_DOG", "Höt.Dög"),
                "coeur" to listOf("cœur"),
            )
            .forEach { (first, equivalents) ->
                var state = analyze(drawing(), first, 6000)
                equivalents.forEachIndexed { index, label ->
                    val now = 9000L + index * 3000
                    state = reducer.drawingChanged(state, now)
                    state = analyze(state, label, now)
                    assertEquals(listOf(first), state.guessHistory.map { it.label })
                    assertEquals(1, state.guessAttempts)
                    assertEquals(listOf(867, 817, 767)[index], state.remainingScore)
                }
            }
    }

    @Test
    fun betterConfidenceCannotRepeat() {
        var state = drawing("cat")
        state =
            reducer.analysis(
                state = state,
                token = state.token,
                predictions = listOf(Prediction("onion", .18f)),
                writingDetected = false,
                now = 6000,
            )
        assertEquals(GamePhase.Drawing, state.phase)
        assertEquals(listOf("onion"), state.guessHistory.map { it.label })
        state = reducer.drawingChanged(state, 7000)
        state =
            reducer.analysis(
                state = state,
                token = state.token,
                predictions = listOf(Prediction("ONION", .30f)),
                writingDetected = false,
                now = 7000,
            )
        assertEquals(GamePhase.Drawing, state.phase)
        assertEquals(listOf("onion"), state.guessHistory.map { it.label })
        assertEquals("ONION", state.pendingGuesses.single().label)
        state = reducer.tick(state, 8999)
        assertEquals("ONION", state.pendingGuesses.single().label)
        state = reducer.tick(state, 9000)
        assertTrue(state.pendingGuesses.isEmpty())
        assertEquals(1, state.guessAttempts)
        assertEquals(867, state.remainingScore)
    }

    @Test
    fun nextRoundCanReuseLabel() {
        var state = analyze(drawing(), "fish", 6000)
        state = reducer.nextRound(reducer.skip(state, 7000), "cat")
        state = reducer.drawingChanged(reducer.startRound(state, 8000), 8000)
        state = analyze(state, "FISH", 13_000)
        assertEquals(listOf("FISH"), state.guessHistory.map { it.label })
        assertEquals(1, state.guessAttempts)
        assertEquals(917, state.remainingScore)
    }

    @Test
    fun lowConfidenceScheduledWin() {
        listOf("Face" to "face", "Onion" to "onion", "Höt Dog" to "HOT_DOG").forEach { (target, guess) ->
            DrawingDifficulty.entries.forEach { model ->
                var state = drawing(target).copy(selectedModel = model)
                state = analyze(state, "fish", 6000)
                state = reducer.drawingChanged(state, 7000)
                state =
                    reducer.analysis(
                        state = state,
                        token = state.token,
                        predictions = listOf(Prediction(guess, .18f)),
                        writingDetected = false,
                        now = 7000,
                    )
                assertEquals(GamePhase.Drawing, state.phase)
                assertEquals(1, state.guessHistory.size)
                assertEquals(GamePhase.Drawing, reducer.tick(state, 8999).phase)
                val won = reducer.tick(state, 9000)
                assertEquals(GamePhase.Recognized, won.phase)
                val expected =
                    when (model) {
                        DrawingDifficulty.EASY -> 867
                        DrawingDifficulty.MEDIUM -> 650
                        DrawingDifficulty.HARD -> 433
                    }
                assertEquals(expected, won.totalScore)
                assertEquals(2, won.guessAttempts)
                assertEquals(listOf("fish", guess), won.guessHistory.map { it.label })
                assertEquals(8000L, won.guessHistory.last().elapsedMilliseconds)
            }
        }
    }

    @Test
    fun pauseInvalidatesQueuedAnswer() {
        val pending = analyze(drawing(), "cat", 1100)
        val pausedState = reducer.pause(pending, 3000)
        assertNull(pausedState.pendingToken)
        val resumed = reducer.resume(pausedState, 10_000)
        assertEquals(0, reducer.tick(resumed, 13_000).guessAttempts)
        val reanalyzed = analyze(reducer.drawingChanged(resumed, 10_001), "cat", 10_001)
        assertEquals(0, reducer.tick(reanalyzed, 12_999).guessAttempts)
        assertEquals(1, reducer.tick(reanalyzed, 13_000).guessAttempts)
    }

    @Test
    fun editsPreserveGuessSchedule() {
        val pending = analyze(drawing(), "cat", 1200)
        val cleared = reducer.edit(pending, 2000)
        assertEquals(5000L, cleared.nextGuessAtMs)
        assertEquals(0, reducer.tick(cleared, 7000).guessAttempts)
        assertTrue(cleared.guesses.isEmpty())
        assertSame(
            cleared,
            reducer.analysis(
                state = cleared,
                token = pending.token,
                predictions = pending.pendingGuesses,
                writingDetected = false,
                now = 7000,
            ),
        )
    }

    @Test
    fun settingsAndWritingBudget() {
        val s =
            reducer.startGame(
                previous = GameState(isPaused = false, selectedModel = DrawingDifficulty.EASY),
                target = "cat",
                timing = reducer.defaultTiming.copy(firstDelayMs = 7500, intervalMs = 4500),
            )
        val first = reducer.drawingChanged(reducer.startRound(s, 0), 0)
        val cheating =
            reducer.analysis(
                state = first,
                token = first.token,
                predictions = listOf(Prediction("cat", .9f)),
                writingDetected = true,
                now = 100,
            )
        assertEquals(GamePhase.CheatingDetected, cheating.phase)
        assertEquals(0, cheating.guessAttempts)
        val next = reducer.nextRound(cheating, "fish")
        assertEquals(7500L, next.nextGuessAtMs)
        assertEquals(4500L, next.guessIntervalMs)
        assertEquals(7500L, reducer.endGame(next).firstGuessDelayMs)
    }

    @Test
    fun historySurvivesEdits() {
        val queued = analyze(drawing(), "fish", 1200)
        assertTrue(queued.guessHistory.isEmpty())
        var s = reducer.tick(queued, 6000)
        assertEquals(listOf(GuessAttempt("fish", .85f, 5000)), s.guessHistory)
        s = reducer.edit(s, 6500)
        assertEquals(1, s.guessHistory.size)
        s = analyze(reducer.drawingChanged(s, 7000), "cat", 7100)
        assertEquals(1, s.guessHistory.size)
        val won = reducer.tick(s, 9000)
        assertEquals(listOf(5000L, 8000L), won.guessHistory.map { it.elapsedMilliseconds })
        assertEquals(won.guessHistory, won.roundResults.single().guessHistory)
        val next = reducer.nextRound(won, "fish")
        assertTrue(next.guessHistory.isEmpty())
        assertEquals(2, next.roundResults.single().guessHistory.size)
        assertTrue(reducer.startGame(next, "cat").roundResults.isEmpty())
    }

    @Test
    fun historyPauseAndDeduplication() {
        var s = analyze(drawing(), "fish", 6000)
        val oldToken = s.token
        s = reducer.resume(reducer.pause(s, 7000), 17_000)
        s = analyze(reducer.drawingChanged(s, 18_000), "cat", 18_000)
        s = reducer.tick(s, 19_000)
        assertEquals(listOf(5000L, 8000L), s.guessHistory.map { it.elapsedMilliseconds })
        assertSame(
            s,
            reducer.analysis(
                state = s,
                token = oldToken,
                predictions = listOf(Prediction("cat", .9f)),
                writingDetected = false,
                now = 20_000,
            ),
        )
        assertEquals(2, s.roundResults.single().guessHistory.size)
    }

    @Test
    fun invalidDelaysRejected() {
        assertThrows(IllegalArgumentException::class.java) { GameConfig(firstGuessDelayMs = -1) }
        assertThrows(IllegalArgumentException::class.java) { GameConfig(guessIntervalMs = 0) }
        GameConfig(firstGuessDelayMs = 0, guessIntervalMs = 1)
    }

    @Test
    fun finishedDrawingReachesFifthTip() {
        val fresh = drawing()
        val labels = listOf("fish", "hat", "dog", "map", "cat")
        var state =
            reducer.analysis(
                state = fresh,
                token = fresh.token,
                predictions = labels.map { Prediction(it, .1f) },
                writingDetected = false,
                now = 1500,
            )
        labels.forEachIndexed { index, expected ->
            val now = 6000L + 3000 * index
            assertEquals(GamePhase.Drawing, reducer.tick(state, now - 1).phase)
            state = reducer.tick(state, now)
            assertEquals(expected, state.guesses.single().label)
            assertEquals(index + 1, state.guessAttempts)
        }
        assertEquals(GamePhase.Recognized, state.phase)
    }

    @Test
    fun lateTipRestartsInterval() {
        var state = drawing()
        state = analyze(state, "fish", 6000)
        state = reducer.drawingChanged(state, 8000)
        state = analyze(state, "fish", 9000)
        assertEquals(1, reducer.tick(state, 15_000).guessAttempts)
        state = reducer.drawingChanged(state, 15_200)
        state =
            reducer.analysis(
                state = state,
                token = state.token,
                predictions = listOf(Prediction("fish", .8f), Prediction("map", .2f)),
                writingDetected = false,
                now = 15_250,
            )
        assertEquals(listOf("fish", "map"), state.guessHistory.map { it.label })
        assertEquals(17_250L, state.nextGuessAtMs)
        state = reducer.drawingChanged(state, 15_500)
        val pending = analyze(state, "cat", 16_000)
        assertEquals(2, reducer.tick(pending, 18_249).guessAttempts)
        assertEquals(GamePhase.Recognized, reducer.tick(pending, 18_250).phase)
    }

    @Test
    fun weakMatchesWaitForInk() {
        val limit = GameConfig().minimumGuessConfidence
        val fresh = drawing()
        val ranking = listOf(Prediction("fish", .5f), Prediction("map", limit), Prediction("cat", limit - .001f))
        var state =
            reducer.analysis(
                state = fresh,
                token = fresh.token,
                predictions = ranking,
                writingDetected = false,
                now = 6000,
            )
        // The target is next in the ranking, but it matches too weakly to be guessed however long the player waits.
        for (now in 6100L..60_000L step 100) state = reducer.tick(state, now)
        assertEquals(GamePhase.Drawing, state.phase)
        assertEquals(listOf("fish", "map"), state.guessHistory.map { it.label })
        state = analyze(reducer.drawingChanged(state, 60_100), "cat", 60_200)
        assertEquals(GamePhase.Recognized, state.phase)
        assertEquals(3, state.guessAttempts)
    }

    @Test
    fun noMatchKeepsFirstTry() {
        val fresh = drawing()
        val unmatched =
            reducer.analysis(
                state = fresh,
                token = fresh.token,
                predictions = listOf(Prediction("cat", .001f)),
                writingDetected = false,
                now = 7000,
            )
        assertEquals(0, reducer.tick(unmatched, 20_000).guessAttempts)
        // Nothing was guessed, so there is no interval to wait out once the drawing matches.
        val matched = analyze(reducer.drawingChanged(unmatched, 20_100), "cat", 20_200)
        assertEquals(GamePhase.Recognized, matched.phase)
        assertEquals(1, matched.guessAttempts)
    }
}
