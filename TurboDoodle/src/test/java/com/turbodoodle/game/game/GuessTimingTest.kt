/*
 * Copyright (c) 2026 Jens Köhler <jens+turbodoodle@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package com.turbodoodle.game.game

import com.turbodoodle.game.ml.DoodleModel
import com.turbodoodle.game.ml.Prediction
import org.junit.Assert.*
import org.junit.Test

class GuessTimingTest {
    private val reducer = GameReducer()

    private fun drawing(target: String = "cat") =
        reducer.drawingChanged(
            reducer.startRound(reducer.startGame(GameState(paused = false), target), 1000),
            1000,
        )

    private fun analyze(s: GameState, label: String, now: Long) =
        reducer.analysis(s, s.token, listOf(Prediction(label, .85f), Prediction("other", .15f)), false, now)

    @Test
    fun firstAttemptExactlyFiveActiveSecondsAfterFirstMark() {
        val pending = analyze(drawing(), "cat", 1200)
        assertTrue(pending.guesses.isEmpty())
        assertEquals(GamePhase.Drawing, pending.phase)
        assertEquals(0, reducer.tick(pending, 5999).guessAttempts)
        val done = reducer.tick(pending, 6000)
        assertEquals(GamePhase.Recognized, done.phase)
        assertEquals(1, done.guessAttempts)
        assertEquals(1, done.guesses.size)
        assertEquals(5000L, done.elapsedMilliseconds)
        assertEquals(1000, done.totalScore)
    }

    @Test
    fun internalUpdatesCannotBypassThreeSecondInterval() {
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
        assertEquals(950, won.totalScore)
    }

    @Test
    fun noCatchUpBurstOrRepeatedTryOfUnchangedInput() {
        val delayed = analyze(drawing(), "fish", 11000)
        assertEquals(1, delayed.guessAttempts)
        assertEquals(13000L, delayed.nextGuessAtMs)
        assertEquals(1, reducer.tick(delayed, 50000).guessAttempts)
        val changed = reducer.drawingChanged(delayed, 12000)
        val queued = analyze(changed, "cat", 12000)
        assertEquals(1, reducer.tick(queued, 13999).guessAttempts)
        assertEquals(2, reducer.tick(queued, 14000).guessAttempts)
    }

    @Test
    fun aPublishedLabelNeverRepeatsWithinTheRound() {
        var state = analyze(drawing(), "fish", 6000)
        assertEquals(listOf("fish"), state.guessHistory.map { it.label })
        state = reducer.drawingChanged(state, 9000)
        state = analyze(state, "fish", 9000)
        assertEquals(listOf("fish"), state.guessHistory.map { it.label })
        assertEquals(1, state.guessAttempts)
        assertEquals(950, state.remainingScore)
    }

    @Test
    fun equivalentPublishedLabelsNeverRepeatWithinTheRound() {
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
                    assertEquals(950, state.remainingScore)
                }
            }
    }

    @Test
    fun equivalentTopLabelCannotRepeatAfterItsConfidenceImproves() {
        var state = drawing("cat")
        state =
            reducer.analysis(
                state,
                state.token,
                listOf(Prediction("onion", .18f)),
                false,
                6000,
            )
        assertEquals(GamePhase.Drawing, state.phase)
        assertEquals(listOf("onion"), state.guessHistory.map { it.label })
        state = reducer.drawingChanged(state, 7000)
        state =
            reducer.analysis(
                state,
                state.token,
                listOf(Prediction("ONION", .30f)),
                false,
                7000,
            )
        assertEquals(GamePhase.Drawing, state.phase)
        assertEquals(listOf("onion"), state.guessHistory.map { it.label })
        assertEquals("ONION", state.pendingGuesses.single().label)
        state = reducer.tick(state, 8999)
        assertEquals("ONION", state.pendingGuesses.single().label)
        state = reducer.tick(state, 9000)
        assertTrue(state.pendingGuesses.isEmpty())
        assertEquals(1, state.guessAttempts)
        assertEquals(950, state.remainingScore)
    }

    @Test
    fun equivalentLabelIsEligibleAgainInTheNextRound() {
        var state = analyze(drawing(), "fish", 6000)
        state = reducer.nextRound(reducer.skip(state, 7000), "cat")
        state = reducer.drawingChanged(reducer.startRound(state, 8000), 8000)
        state = analyze(state, "FISH", 13000)
        assertEquals(listOf("FISH"), state.guessHistory.map { it.label })
        assertEquals(1, state.guessAttempts)
        assertEquals(950, state.remainingScore)
    }

    @Test
    fun matchingLowConfidenceGuessWinsOnlyAtScheduledTimeWithoutPenalty() {
        listOf("Face" to "face", "Onion" to "onion", "Höt Dog" to "HOT_DOG").forEach { (target, guess) ->
            DoodleModel.entries.forEach { model ->
                var state = drawing(target).copy(selectedModel = model)
                state = analyze(state, "fish", 6000)
                state = reducer.drawingChanged(state, 7000)
                state = reducer.analysis(state, state.token, listOf(Prediction(guess, .18f)), false, 7000)
                assertEquals(GamePhase.Drawing, state.phase)
                assertEquals(1, state.guessHistory.size)
                assertEquals(GamePhase.Drawing, reducer.tick(state, 8999).phase)
                val won = reducer.tick(state, 9000)
                assertEquals(GamePhase.Recognized, won.phase)
                assertEquals(950, won.totalScore)
                assertEquals(2, won.guessAttempts)
                assertEquals(listOf("fish", guess), won.guessHistory.map { it.label })
                assertEquals(8000L, won.guessHistory.last().elapsedMilliseconds)
            }
        }
    }

    @Test
    fun pauseExcludesWaitingAndInvalidatesQueuedAnswer() {
        val pending = analyze(drawing(), "cat", 1100)
        val paused = reducer.pause(pending, 3000)
        assertNull(paused.pendingToken)
        val resumed = reducer.resume(paused, 10000)
        assertEquals(0, reducer.tick(resumed, 13000).guessAttempts)
        val reanalyzed = analyze(reducer.drawingChanged(resumed, 10001), "cat", 10001)
        assertEquals(0, reducer.tick(reanalyzed, 12999).guessAttempts)
        assertEquals(1, reducer.tick(reanalyzed, 13000).guessAttempts)
    }

    @Test
    fun destructiveEditDropsQueuedGuessWithoutRestartingSchedule() {
        val pending = analyze(drawing(), "cat", 1200)
        val cleared = reducer.edit(pending, 2000)
        assertEquals(5000L, cleared.nextGuessAtMs)
        assertEquals(0, reducer.tick(cleared, 7000).guessAttempts)
        assertTrue(cleared.guesses.isEmpty())
        assertSame(cleared, reducer.analysis(cleared, pending.token, pending.pendingGuesses, false, 7000))
    }

    @Test
    fun settingsApplyToNewRoundsAndWritingBypassesObjectGuessBudget() {
        val s = reducer.startGame(GameState(paused = false), "cat", 7500, 4500)
        val first = reducer.drawingChanged(reducer.startRound(s, 0), 0)
        val cheating = reducer.analysis(first, first.token, listOf(Prediction("cat", .9f)), true, 100)
        assertEquals(GamePhase.CheatingDetected, cheating.phase)
        assertEquals(0, cheating.guessAttempts)
        val next = reducer.nextRound(cheating, "fish")
        assertEquals(7500L, next.nextGuessAtMs)
        assertEquals(4500L, next.guessIntervalMs)
        assertEquals(7500L, reducer.endGame(next).firstGuessDelayMs)
    }

    @Test
    fun historyRecordsCommittedTimeOnlyAndSurvivesEditsAndRoundResults() {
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
    fun historyExcludesPausedTimeAndIgnoresDuplicateDelivery() {
        var s = analyze(drawing(), "fish", 6000)
        val oldToken = s.token
        s = reducer.resume(reducer.pause(s, 7000), 17000)
        s = analyze(reducer.drawingChanged(s, 18000), "cat", 18000)
        s = reducer.tick(s, 19000)
        assertEquals(listOf(5000L, 8000L), s.guessHistory.map { it.elapsedMilliseconds })
        assertSame(s, reducer.analysis(s, oldToken, listOf(Prediction("cat", .9f)), false, 20000))
        assertEquals(2, s.roundResults.single().guessHistory.size)
    }

    @Test
    fun delayConfigurationRejectsNegativeOrZeroIntervals() {
        assertThrows(IllegalArgumentException::class.java) { GameConfig(firstGuessDelayMs = -1) }
        assertThrows(IllegalArgumentException::class.java) { GameConfig(guessIntervalMs = 0) }
        GameConfig(firstGuessDelayMs = 0, guessIntervalMs = 1)
    }
}
