/*
 * Copyright (c) 2026 Jens Köhler <jens+turbodoodle@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package com.turbodoodle.game.game

import com.turbodoodle.game.ml.DoodleModel
import com.turbodoodle.game.ml.Prediction

enum class AppRoute {
    Home,
    Help,
    About,
    Game,
}

enum class GameMode {
    EASY,
    MEDIUM,
    DIFFICULT,
    INCREASING,
    RANDOM,
}

enum class GamePhase {
    WaitingToDraw,
    Drawing,
    Recognized,
    CheatingDetected,
    Skipped,
    TurnFailed,
    GameComplete,
}

enum class RoundOutcome {
    RECOGNIZED,
    WRITING_DETECTED,
    SKIPPED,
    TIMED_OUT,
    OUT_OF_POINTS,
}

data class GuessAttempt(val label: String, val confidence: Float, val elapsedMilliseconds: Long)

data class RoundResult(
    val target: String,
    val elapsedMilliseconds: Long,
    val points: Int,
    val outcome: RoundOutcome,
    val guessHistory: List<GuessAttempt> = emptyList(),
    val model: DoodleModel = DoodleModel.QUICK_DRAW_100,
    val timeLimitMs: Long = model.defaultRoundDurationMs,
    val playerIndex: Int = 0,
)

data class AnalysisToken(val sessionId: Long, val roundId: Long, val editEpoch: Long, val drawingRevision: Long)

data class GameState(
    val selectedModel: DoodleModel = DoodleModel.QUICK_DRAW_100,
    val gameMode: GameMode = GameMode.INCREASING,
    val route: AppRoute = AppRoute.Home,
    val target: String = "",
    val phase: GamePhase = GamePhase.WaitingToDraw,
    val currentRound: Int = 1,
    val totalRounds: Int = 3,
    val players: List<String> = listOf(""),
    val currentPlayerIndex: Int = 0,
    val elapsedMilliseconds: Long = 0,
    val accumulatedMs: Long = 0,
    val startedAtMillis: Long? = null,
    val paused: Boolean = true,
    val sessionId: Long = 0,
    val roundId: Long = 0,
    val editEpoch: Long = 0,
    val drawingRevision: Long = 0,
    val lastAcceptedRevision: Long = -1,
    val guesses: List<Prediction> = emptyList(),
    val pendingGuesses: List<Prediction> = emptyList(),
    val pendingToken: AnalysisToken? = null,
    val firstGuessDelayMs: Long = selectedModel.defaultFirstGuessDelayMs,
    val guessIntervalMs: Long = selectedModel.defaultGuessIntervalMs,
    val nextGuessAtMs: Long = firstGuessDelayMs,
    val guessAttempts: Int = 0,
    val guessHistory: List<GuessAttempt> = emptyList(),
    val roundDurationMs: Long = selectedModel.defaultRoundDurationMs,
    val firstGuessAtMs: Long? = null,
    val roundMaximumScore: Int = selectedModel.maximumScore,
    val remainingScore: Int = roundMaximumScore,
    val roundTimeLeftMs: Long = roundDurationMs,
    val timedOut: Boolean = false,
    val roundResults: List<RoundResult> = emptyList(),
    val loading: Boolean = false,
    val demo: Boolean = true,
    val writingUnavailable: Boolean = true,
    val error: String? = null,
    val allowDemo: Boolean = false,
) {
    val multiplayer
        get() = players.size > 1

    val currentPlayerResults
        get() = resultsForPlayer(currentPlayerIndex)

    val currentPlayerScore
        get() = currentPlayerResults.sumOf { it.points }

    val allTurnsFinished
        get() = roundResults.size >= totalRounds * players.size

    val nextRoundNumber
        get() = roundResults.size / players.size + 1

    fun resultsForPlayer(index: Int) = roundResults.filter { it.playerIndex == index }

    val totalScore
        get() = roundResults.sumOf { it.points }

    val terminal
        get() =
            phase in setOf(GamePhase.Recognized, GamePhase.CheatingDetected, GamePhase.Skipped, GamePhase.TurnFailed)

    val roundStartEnabled
        get() = route == AppRoute.Game && phase == GamePhase.WaitingToDraw && !paused && !loading && error == null

    val drawingEnabled
        get() = route == AppRoute.Game && !paused && !loading && error == null && phase == GamePhase.Drawing

    val token
        get() = AnalysisToken(sessionId, roundId, editEpoch, drawingRevision)

    val averageRecognitionMs: Long?
        get() =
            roundResults
                .filter { it.outcome == RoundOutcome.RECOGNIZED }
                .takeIf { it.isNotEmpty() }
                ?.map { it.elapsedMilliseconds.toDouble() }
                ?.average()
                ?.toLong()
}

/** Pure transitions. The caller serializes events and injects monotonic acceptance time. */
class GameReducer(private val config: GameConfig = GameConfig()) {

    fun startGame(
        previous: GameState,
        target: String,
        firstGuessDelayMs: Long = config.firstGuessDelayMs,
        guessIntervalMs: Long = config.guessIntervalMs,
        roundDurationMs: Long = config.roundDurationMs,
        maximumScore: Int = config.maximumScore,
    ): GameState =
        GameState(
            route = AppRoute.Game,
            target = target,
            totalRounds = config.rounds,
            players = previous.players,
            sessionId = previous.sessionId + 1,
            roundId = previous.roundId + 1,
            editEpoch = previous.editEpoch + 1,
            paused = previous.paused,
            demo = previous.demo,
            selectedModel = previous.selectedModel,
            gameMode = previous.gameMode,
            firstGuessDelayMs = firstGuessDelayMs,
            guessIntervalMs = guessIntervalMs,
            nextGuessAtMs = firstGuessDelayMs,
            roundDurationMs = roundDurationMs,
            roundMaximumScore = maximumScore,
            remainingScore = maximumScore,
        )

    fun elapsed(state: GameState, now: Long): Long =
        state.accumulatedMs + (state.startedAtMillis?.let { (now - it).coerceAtLeast(0) } ?: 0L)

    /** Reveals the prompt and starts the round clock with a fresh fixed score. */
    fun startRound(state: GameState, now: Long): GameState {
        if (!state.roundStartEnabled) return state
        return state.copy(
            phase = GamePhase.Drawing,
            startedAtMillis = now,
            accumulatedMs = 0,
            elapsedMilliseconds = 0,
            firstGuessAtMs = 0,
            remainingScore = state.roundMaximumScore,
            roundTimeLeftMs = state.roundDurationMs,
            nextGuessAtMs = state.firstGuessDelayMs,
        )
    }

    fun drawingChanged(state: GameState, now: Long): GameState {
        if (!state.drawingEnabled) return state
        return state.copy(
            drawingRevision = state.drawingRevision + 1,
            elapsedMilliseconds = elapsed(state, now),
        )
    }

    fun edit(state: GameState, now: Long): GameState {
        if (!state.drawingEnabled) return state
        return state.copy(
            editEpoch = state.editEpoch + 1,
            drawingRevision = state.drawingRevision + 1,
            guesses = emptyList(),
            pendingGuesses = emptyList(),
            pendingToken = null,
            elapsedMilliseconds = elapsed(state, now),
        )
    }

    fun tick(state: GameState, now: Long): GameState =
        if (state.phase == GamePhase.Drawing && !state.paused)
            attempt(updateBudget(state.copy(elapsedMilliseconds = elapsed(state, now)), now), now)
        else state

    fun pause(state: GameState, now: Long): GameState {
        if (state.paused) return state
        val elapsed = elapsed(state, now)
        return state.copy(
            paused = true,
            accumulatedMs = elapsed,
            startedAtMillis = null,
            elapsedMilliseconds = elapsed,
            editEpoch = state.editEpoch + 1,
            guesses = emptyList(),
            pendingGuesses = emptyList(),
            pendingToken = null,
        )
    }

    fun resume(state: GameState, now: Long): GameState {
        if (!state.paused) return state
        return state.copy(
            paused = false,
            startedAtMillis = if (state.phase == GamePhase.Drawing && state.error == null) now else null,
            editEpoch = state.editEpoch + 1,
        )
    }

    fun accepts(state: GameState, token: AnalysisToken): Boolean =
        state.drawingEnabled &&
            state.phase == GamePhase.Drawing &&
            matchesEpoch(state, token) &&
            token.drawingRevision > state.lastAcceptedRevision &&
            token.drawingRevision <= state.drawingRevision

    private fun matchesEpoch(state: GameState, token: AnalysisToken): Boolean =
        token.sessionId == state.sessionId && token.roundId == state.roundId && token.editEpoch == state.editEpoch

    fun analysis(
        state: GameState,
        token: AnalysisToken,
        predictions: List<Prediction>,
        writingDetected: Boolean,
        now: Long,
    ): GameState {
        if (!accepts(state, token)) return state
        val current = updateBudget(state, now)
        if (current.phase != GamePhase.Drawing) return current
        val updated = current.copy(lastAcceptedRevision = token.drawingRevision)
        // Anti-writing detection is independent of the object-guess budget and wins immediately.
        if (writingDetected) return finish(updated, RoundOutcome.WRITING_DETECTED, now)
        // Internal analysis may run continuously. It cannot publish or win until a try is due.
        return attempt(updated.copy(pendingGuesses = predictions, pendingToken = token), now)
    }

    private fun attempt(state: GameState, now: Long): GameState {
        val token = state.pendingToken ?: return state
        if (!state.drawingEnabled || state.phase != GamePhase.Drawing || !matchesEpoch(state, token)) return state
        val elapsed = elapsed(state, now)
        if (elapsed < state.nextGuessAtMs || state.pendingGuesses.isEmpty()) return state
        // Inference may prepare a result at any time, but only this scheduled boundary
        // checks it. A label already judged in this round stays judged, even if its
        // spelling or confidence changes later.
        val candidate = state.pendingGuesses.first()
        if (hasGuessed(state, candidate.label)) {
            return state.copy(pendingGuesses = emptyList(), pendingToken = null)
        }
        val recognized = RecognitionPolicy().recognizes(state.target, state.pendingGuesses)
        if (recognized) {
            return finish(
                state.copy(
                    guesses = listOf(candidate),
                    pendingGuesses = emptyList(),
                    pendingToken = null,
                    guessAttempts = state.guessAttempts + 1,
                    guessHistory = state.guessHistory + GuessAttempt(candidate.label, candidate.confidence, elapsed),
                    nextGuessAtMs = elapsed + state.guessIntervalMs,
                    elapsedMilliseconds = elapsed,
                    firstGuessAtMs = state.firstGuessAtMs ?: elapsed,
                ),
                RoundOutcome.RECOGNIZED,
                now,
            )
        }
        // Schedule from the actual attempt time so slow frames never produce catch-up bursts.
        val tried =
            state.copy(
                guesses = listOf(candidate),
                pendingGuesses = emptyList(),
                pendingToken = null,
                guessAttempts = state.guessAttempts + 1,
                guessHistory = state.guessHistory + GuessAttempt(candidate.label, candidate.confidence, elapsed),
                nextGuessAtMs = elapsed + state.guessIntervalMs,
                elapsedMilliseconds = elapsed,
                firstGuessAtMs = state.firstGuessAtMs ?: elapsed,
            )
        val penalized =
            tried.copy(
                remainingScore =
                    ScoreCalculator(state.roundMaximumScore, config.wrongGuessPenalty).calculate(tried.guessAttempts),
            )
        return if (penalized.remainingScore == 0) finish(penalized, RoundOutcome.OUT_OF_POINTS, now) else penalized
    }

    private fun hasGuessed(state: GameState, label: String): Boolean =
        state.guessHistory.any { LabelComparator.equivalent(it.label, label) }

    private fun updateBudget(state: GameState, now: Long): GameState {
        if (!state.drawingEnabled || state.phase != GamePhase.Drawing) return state
        val timeLeft = (state.roundDurationMs - elapsed(state, now)).coerceAtLeast(0)
        val updated = state.copy(roundTimeLeftMs = timeLeft)
        return if (timeLeft == 0L) finish(updated.copy(remainingScore = 0), RoundOutcome.TIMED_OUT, now) else updated
    }

    fun skip(state: GameState, now: Long): GameState {
        if (!state.drawingEnabled) return state
        val current = updateBudget(state, now)
        return if (current.phase != GamePhase.Drawing) current else finish(current, RoundOutcome.SKIPPED, now)
    }

    private fun finish(state: GameState, outcome: RoundOutcome, now: Long): GameState {
        val elapsed = elapsed(state, now)
        val result =
            RoundResult(
                state.target,
                elapsed,
                if (outcome == RoundOutcome.RECOGNIZED) state.remainingScore else 0,
                outcome,
                state.guessHistory.toList(),
                state.selectedModel,
                state.roundDurationMs,
                state.currentPlayerIndex,
            )
        return state.copy(
            phase =
                when (outcome) {
                    RoundOutcome.RECOGNIZED -> GamePhase.Recognized
                    RoundOutcome.WRITING_DETECTED -> GamePhase.CheatingDetected
                    RoundOutcome.SKIPPED -> GamePhase.Skipped
                    RoundOutcome.TIMED_OUT,
                    RoundOutcome.OUT_OF_POINTS ->
                        if (state.multiplayer) GamePhase.TurnFailed else GamePhase.GameComplete
                },
            elapsedMilliseconds = elapsed,
            accumulatedMs = elapsed,
            startedAtMillis = null,
            pendingGuesses = emptyList(),
            pendingToken = null,
            timedOut = outcome == RoundOutcome.TIMED_OUT,
            editEpoch = state.editEpoch + 1,
            roundResults = state.roundResults + result,
        )
    }

    fun nextRound(
        state: GameState,
        target: String,
        model: DoodleModel = state.selectedModel,
        firstGuessDelayMs: Long = state.firstGuessDelayMs,
        guessIntervalMs: Long = state.guessIntervalMs,
        roundDurationMs: Long = state.roundDurationMs,
        maximumScore: Int = state.roundMaximumScore,
    ): GameState {
        if (!state.terminal) return state
        if (state.allTurnsFinished)
            return state.copy(
                phase = GamePhase.GameComplete,
                editEpoch = state.editEpoch + 1,
            )
        return state.copy(
            target = target,
            selectedModel = model,
            firstGuessDelayMs = firstGuessDelayMs,
            guessIntervalMs = guessIntervalMs,
            roundDurationMs = roundDurationMs,
            roundTimeLeftMs = roundDurationMs,
            phase = GamePhase.WaitingToDraw,
            currentRound = state.nextRoundNumber,
            currentPlayerIndex = state.roundResults.size % state.players.size,
            roundId = state.roundId + 1,
            editEpoch = state.editEpoch + 1,
            drawingRevision = 0,
            lastAcceptedRevision = -1,
            elapsedMilliseconds = 0,
            accumulatedMs = 0,
            startedAtMillis = null,
            guesses = emptyList(),
            pendingGuesses = emptyList(),
            pendingToken = null,
            nextGuessAtMs = firstGuessDelayMs,
            guessAttempts = 0,
            guessHistory = emptyList(),
            firstGuessAtMs = null,
            timedOut = false,
            roundMaximumScore = maximumScore,
            remainingScore = maximumScore,
        )
    }

    fun endGame(state: GameState): GameState =
        GameState(
            sessionId = state.sessionId,
            roundId = state.roundId,
            editEpoch = state.editEpoch + 1,
            paused = state.paused,
            demo = state.demo,
            firstGuessDelayMs = state.firstGuessDelayMs,
            guessIntervalMs = state.guessIntervalMs,
            totalRounds = config.rounds,
            roundDurationMs = state.roundDurationMs,
            roundMaximumScore = state.selectedModel.maximumScore,
            remainingScore = state.selectedModel.maximumScore,
            selectedModel = state.selectedModel,
            gameMode = state.gameMode,
            players = state.players,
        )
}
