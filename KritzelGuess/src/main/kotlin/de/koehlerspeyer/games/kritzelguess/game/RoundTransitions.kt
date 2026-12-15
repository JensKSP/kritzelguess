/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.game

/** Pure timing, token validation, and recognition transitions for one round. */
internal object RoundTransitions {
    fun elapsed(state: GameState, now: Long): Long =
        state.accumulatedMs + (state.startedAtMillis?.let { (now - it).coerceAtLeast(0) } ?: 0L)

    fun accepts(state: GameState, token: AnalysisToken): Boolean =
        state.isDrawingEnabled &&
            state.phase == GamePhase.Drawing &&
            matchesEpoch(state, token) &&
            token.drawingRevision > state.lastAcceptedRevision &&
            token.drawingRevision <= state.drawingRevision

    private fun matchesEpoch(state: GameState, token: AnalysisToken): Boolean =
        token.sessionId == state.sessionId && token.roundId == state.roundId && token.editEpoch == state.editEpoch

    fun attempt(state: GameState, now: Long, sampledWhenDue: Boolean = false): GameState {
        val token = state.pendingToken
        val elapsed = elapsed(state, now)
        val isReady = state.isDrawingEnabled && state.phase == GamePhase.Drawing && state.pendingGuesses.isNotEmpty()
        val isCurrent =
            token != null &&
                matchesEpoch(state, token) &&
                (token.drawingRevision == state.drawingRevision || sampledWhenDue)
        if (!isReady || !isCurrent || elapsed < state.nextGuessAtMs) return state
        // Inference may prepare a result at any time, but only this scheduled boundary
        // checks it. A label already judged in this round stays judged, even if its
        // spelling or confidence changes later.
        val remaining = state.pendingGuesses.dropWhile { hasGuessed(state, it.label) }
        return if (remaining.isEmpty()) {
            state.copy(pendingGuesses = emptyList(), pendingToken = null)
        } else {
            commitGuess(state.copy(pendingGuesses = remaining), now, elapsed)
        }
    }

    private fun commitGuess(state: GameState, now: Long, elapsed: Long): GameState {
        val candidate = state.pendingGuesses.first()
        val isRecognized = RecognitionPolicy().recognizes(state.target, listOf(candidate))
        // Schedule from the actual attempt time so slow frames never produce catch-up bursts.
        val updated =
            state.copy(
                guesses = listOf(candidate),
                pendingGuesses = state.pendingGuesses.drop(1),
                guessAttempts = state.guessAttempts + 1,
                guessHistory = state.guessHistory + GuessAttempt(candidate.label, candidate.confidence, elapsed),
                nextGuessAtMs = elapsed + state.guessIntervalMs,
                elapsedMilliseconds = elapsed,
                firstGuessAtMs = state.firstGuessAtMs ?: elapsed,
            )
        return if (isRecognized) finish(updated, RoundOutcome.RECOGNIZED, now) else updated
    }

    private fun hasGuessed(state: GameState, label: String): Boolean =
        state.guessHistory.any { LabelComparator.equivalent(first = it.label, second = label) }

    fun updateBudget(state: GameState, now: Long): GameState {
        if (state.isPractice || !state.isDrawingEnabled || state.phase != GamePhase.Drawing) return state
        val elapsed = elapsed(state, now)
        val timeLeft = (state.roundDurationMs - elapsed).coerceAtLeast(0)
        val updated =
            state.copy(
                elapsedMilliseconds = elapsed,
                roundTimeLeftMs = timeLeft,
                remainingScore = state.scoreAt(elapsedMs = elapsed),
            )
        return if (timeLeft == 0L) finish(updated.copy(remainingScore = 0), RoundOutcome.TIMED_OUT, now) else updated
    }

    fun finish(state: GameState, outcome: RoundOutcome, now: Long): GameState {
        val elapsed = elapsed(state, now)
        // Practice ends with feedback only. It never produces a scored turn or advances a match.
        if (state.isPractice) {
            return state.copy(
                phase = if (outcome == RoundOutcome.RECOGNIZED) GamePhase.Recognized else GamePhase.TurnFailed,
                startedAtMillis = null,
                pendingGuesses = emptyList(),
                pendingToken = null,
            )
        }
        val result =
            RoundResult(
                target = state.target,
                elapsedMilliseconds = elapsed,
                points = if (outcome == RoundOutcome.RECOGNIZED) state.remainingScore else 0,
                outcome = outcome,
                guessHistory = state.guessHistory.toList(),
                model = state.selectedModel,
                timeLimitMs = state.roundDurationMs,
                playerIndex = state.currentPlayerIndex,
            )
        return state.copy(
            phase =
                when (outcome) {
                    RoundOutcome.RECOGNIZED -> GamePhase.Recognized
                    RoundOutcome.WRITING_DETECTED -> GamePhase.CheatingDetected
                    RoundOutcome.SKIPPED -> GamePhase.Skipped
                    RoundOutcome.TIMED_OUT -> GamePhase.TurnFailed
                },
            elapsedMilliseconds = elapsed,
            accumulatedMs = elapsed,
            startedAtMillis = null,
            pendingGuesses = emptyList(),
            pendingToken = null,
            isTimedOut = outcome == RoundOutcome.TIMED_OUT,
            editEpoch = state.editEpoch + 1,
            roundResults = state.roundResults + result,
        )
    }
}
