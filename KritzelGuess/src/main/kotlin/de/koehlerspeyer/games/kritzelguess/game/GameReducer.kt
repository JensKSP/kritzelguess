/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.game

import de.koehlerspeyer.games.kritzelguess.game.RoundTransitions.accepts
import de.koehlerspeyer.games.kritzelguess.game.RoundTransitions.attempt
import de.koehlerspeyer.games.kritzelguess.game.RoundTransitions.elapsed
import de.koehlerspeyer.games.kritzelguess.game.RoundTransitions.finish
import de.koehlerspeyer.games.kritzelguess.game.RoundTransitions.updateBudget
import de.koehlerspeyer.games.kritzelguess.ml.AnalysisRequest
import de.koehlerspeyer.games.kritzelguess.ml.AnalysisResult
import de.koehlerspeyer.games.kritzelguess.ml.DrawingDifficulty
import de.koehlerspeyer.games.kritzelguess.ml.ModelTiming
import de.koehlerspeyer.games.kritzelguess.ml.Prediction
import de.koehlerspeyer.games.kritzelguess.ml.WritingDetection

/** Session and lifecycle transitions; round inference is handled by [RoundTransitions]. */
/** Pure transitions. The caller serializes events and injects monotonic acceptance time. */
internal class GameReducer(private val config: GameConfig = GameConfig()) {
    val defaultTiming =
        ModelTiming(
            firstDelayMs = config.firstGuessDelayMs,
            intervalMs = config.guessIntervalMs,
            durationMs = config.roundDurationMs,
        )

    fun startGame(
        previous: GameState,
        target: String,
        timing: ModelTiming = defaultTiming,
        maximumScore: Int = config.maximumScore,
    ): GameState {
        val (firstGuessDelayMs, guessIntervalMs, roundDurationMs) = timing
        return GameState(
            route = AppRoute.Game,
            target = target,
            totalRounds = config.rounds,
            players = previous.players,
            sessionId = previous.sessionId + 1,
            roundId = previous.roundId + 1,
            editEpoch = previous.editEpoch + 1,
            isPaused = previous.isPaused,
            isDemo = previous.isDemo,
            selectedModel = previous.selectedModel,
            format = previous.format,
            gameMode = previous.gameMode,
            firstGuessDelayMs = firstGuessDelayMs,
            guessIntervalMs = guessIntervalMs,
            nextGuessAtMs = firstGuessDelayMs,
            roundDurationMs = roundDurationMs,
            roundBaseScore = maximumScore,
            roundTimeLeftMs = roundDurationMs,
        )
    }

    /** Reveals the prompt and starts the round clock with the duration-adjusted starting score. */
    fun startRound(state: GameState, now: Long): GameState {
        if (!state.isRoundStartEnabled) return state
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
        if (!state.isDrawingEnabled) return state
        return state.copy(
            drawingRevision = state.drawingRevision + 1,
            elapsedMilliseconds = elapsed(state, now),
        )
    }

    fun edit(state: GameState, now: Long): GameState {
        if (!state.isDrawingEnabled) return state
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
        when {
            state.phase != GamePhase.Drawing || state.isPaused -> state
            state.isPractice -> attempt(state.withWait(elapsed(state, now)), now)
            else -> attempt(updateBudget(state.copy(elapsedMilliseconds = elapsed(state, now)), now), now)
        }

    fun pause(state: GameState, now: Long): GameState {
        if (state.isPaused) return state
        val current = updateBudget(state, now)
        val elapsed = elapsed(current, now)
        return current.copy(
            isPaused = true,
            accumulatedMs = elapsed,
            startedAtMillis = null,
            elapsedMilliseconds = elapsed,
            editEpoch = current.editEpoch + 1,
            guesses = emptyList(),
            pendingGuesses = emptyList(),
            pendingToken = null,
        )
    }

    fun resume(state: GameState, now: Long): GameState {
        if (!state.isPaused) return state
        return state.copy(
            isPaused = false,
            startedAtMillis = if (state.phase == GamePhase.Drawing && state.error == null) now else null,
            editEpoch = state.editEpoch + 1,
        )
    }

    fun analysis(
        state: GameState,
        token: AnalysisToken,
        predictions: List<Prediction>,
        writingDetected: Boolean,
        now: Long,
    ): GameState {
        if (!accepts(state, token)) return state
        val current = updateBudget(state, now)
        val updated = current.copy(lastAcceptedRevision = token.drawingRevision)
        val matches = predictions.filter { it.confidence >= config.minimumGuessConfidence }
        return when {
            current.phase != GamePhase.Drawing -> current
            // Anti-writing detection is independent of the object-guess budget and wins immediately.
            writingDetected -> finish(updated, RoundOutcome.WRITING_DETECTED, now)
            // Internal analysis cannot publish or win until a try is due.
            else ->
                attempt(
                    updated.copy(pendingGuesses = matches, pendingToken = token),
                    now,
                    sampledWhenDue = token.sampledAtElapsedMs >= updated.nextGuessAtMs,
                )
        }
    }

    fun skip(state: GameState, now: Long): GameState {
        if (!state.isDrawingEnabled) return state
        val current = updateBudget(state, now)
        return if (current.phase != GamePhase.Drawing) current else finish(current, RoundOutcome.SKIPPED, now)
    }

    fun nextRound(
        state: GameState,
        target: String,
        model: DrawingDifficulty = state.selectedModel,
        timing: ModelTiming = state.roundTiming,
        maximumScore: Int = state.roundBaseScore,
    ): GameState {
        val (firstGuessDelayMs, guessIntervalMs, roundDurationMs) = timing
        if (!state.isTerminal) return state
        return if (state.areAllTurnsFinished) {
            state.copy(
                phase = GamePhase.GameComplete,
                editEpoch = state.editEpoch + 1,
            )
        } else {
            state.copy(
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
                isTimedOut = false,
                roundBaseScore = maximumScore,
                remainingScore =
                    state.format.scoreAt(
                        basePoints = maximumScore,
                        standardMs = model.defaultRoundDurationMs,
                        roundMs = roundDurationMs,
                    ),
            )
        }
    }

    fun endGame(state: GameState): GameState =
        GameState(
            sessionId = state.sessionId,
            roundId = state.roundId,
            editEpoch = state.editEpoch + 1,
            isPaused = state.isPaused,
            isDemo = state.isDemo,
            firstGuessDelayMs = state.firstGuessDelayMs,
            guessIntervalMs = state.guessIntervalMs,
            totalRounds = config.rounds,
            roundDurationMs = state.roundDurationMs,
            roundBaseScore = state.selectedModel.maximumScore,
            selectedModel = state.selectedModel,
            format = state.format,
            gameMode = state.gameMode,
            players = state.players,
        )
}

internal fun GameReducer.applyAnalysis(
    state: GameState,
    request: AnalysisRequest,
    result: AnalysisResult,
    now: Long,
): GameState {
    val updated =
        analysis(
            state = state,
            token = request.token,
            predictions = result.predictions,
            writingDetected = result.writing == WritingDetection.Detected,
            now = now,
        )
    if (updated == state) return state
    return updated.copy(isWritingUnavailable = result.writing == WritingDetection.Unavailable)
}

// A practice attempt lives inside the profile. The clock only spaces guesses and never sets a deadline.
internal fun GameReducer.practice(state: GameState, target: String?, now: Long): GameState {
    val profile = endGame(state).copy(route = AppRoute.Profile, isLoading = state.isLoading)
    if (target == null) return profile
    return profile.copy(
        isPractice = true,
        target = target,
        roundId = state.roundId + 1,
        phase = GamePhase.Drawing,
        startedAtMillis = now.takeUnless { state.isPaused },
        nextGuessAtMs = 0,
        remainingScore = 0,
    )
}

// A bar shows how long the next guess still takes. Once it is due, only new ink changes anything.
private fun GameState.withWait(elapsedMs: Long): GameState =
    copy(elapsedMilliseconds = maxOf(a = elapsedMilliseconds, b = minOf(a = elapsedMs, b = nextGuessAtMs)))
