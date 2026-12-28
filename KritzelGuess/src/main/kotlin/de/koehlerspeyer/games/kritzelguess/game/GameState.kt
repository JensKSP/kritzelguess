/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.game

import de.koehlerspeyer.games.kritzelguess.ml.DrawingDifficulty
import de.koehlerspeyer.games.kritzelguess.ml.ModelTiming
import de.koehlerspeyer.games.kritzelguess.ml.Prediction

internal enum class AppRoute {
    Home,
    Help,
    About,
    Profile,
    Game,
    Journey;

    /** A page opened from Home: going back changes only the route and keeps the loaded model. */
    val isPage: Boolean
        get() = this == Help || this == About || this == Profile || this == Journey
}

internal enum class GamePhase {
    WaitingToDraw,
    Drawing,
    Recognized,
    CheatingDetected,
    Skipped,
    TurnFailed,
    GameComplete,
}

internal enum class RoundOutcome {
    RECOGNIZED,
    WRITING_DETECTED,
    SKIPPED,
    TIMED_OUT,
}

internal data class GuessAttempt(val label: String, val confidence: Float, val elapsedMilliseconds: Long)

internal data class RoundResult(
    val target: String,
    val elapsedMilliseconds: Long,
    val points: Int,
    val outcome: RoundOutcome,
    val guessHistory: List<GuessAttempt> = emptyList(),
    val model: DrawingDifficulty = DrawingDifficulty.EASY,
    val timeLimitMs: Long = model.defaultRoundDurationMs,
    val playerIndex: Int = 0,
)

internal data class AnalysisToken(
    val sessionId: Long,
    val roundId: Long,
    val editEpoch: Long,
    val drawingRevision: Long,
    val sampledAtElapsedMs: Long = -1,
)

internal data class GameState(
    val selectedModel: DrawingDifficulty = DrawingDifficulty.EASY,
    val format: GameFormat = GameFormat.POINTS_CHALLENGE,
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
    val isPaused: Boolean = true,
    /** The player left the app mid-drawing; the clock waits for Resume. */
    val isResumeHeld: Boolean = false,
    val sessionId: Long = 0,
    val localSessionId: String = "",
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
    val roundBaseScore: Int = selectedModel.maximumScore,
    val remainingScore: Int =
        format.scoreAt(
            basePoints = roundBaseScore,
            standardMs = selectedModel.defaultRoundDurationMs,
            roundMs = roundDurationMs,
        ),
    val roundTimeLeftMs: Long = roundDurationMs,
    val isTimedOut: Boolean = false,
    val roundResults: List<RoundResult> = emptyList(),
    val isLoading: Boolean = false,
    val isDemo: Boolean = true,
    val isWritingUnavailable: Boolean = true,
    val error: String? = null,
    val isDemoAllowed: Boolean = false,
    val isNetworkGame: Boolean = false,
    val isPractice: Boolean = false,
) {

    val isAllYouCanDraw
        get() = format == GameFormat.ALL_YOU_CAN_DRAW

    val roundMaximumScore
        get() = scoreAt(elapsedMs = 0)

    val isMultiplayer
        get() = players.size > 1

    val currentPlayerResults
        get() = resultsForPlayer(currentPlayerIndex)

    val currentPlayerScore
        get() = currentPlayerResults.sumOf { it.points }

    val areAllTurnsFinished
        get() =
            if (isAllYouCanDraw) {
                roundResults.lastOrNull()?.let { it.outcome != RoundOutcome.RECOGNIZED } == true
            } else {
                roundResults.size >= totalRounds * players.size
            }

    val nextRoundNumber
        get() = roundResults.size / players.size + 1

    val totalScore
        get() = roundResults.sumOf { it.points }

    val isTerminal
        get() =
            phase in setOf(GamePhase.Recognized, GamePhase.CheatingDetected, GamePhase.Skipped, GamePhase.TurnFailed)

    val isRoundStartEnabled
        get() = route == AppRoute.Game && phase == GamePhase.WaitingToDraw && !isPaused && !isLoading && error == null

    val isLocalCollectionWin
        get() =
            route == AppRoute.Game &&
                phase == GamePhase.Recognized &&
                !isNetworkGame &&
                !isDemo &&
                currentPlayerIndex == 0

    val isCanvasOpen
        get() = route == AppRoute.Game || isPractice

    val isDrawingEnabled
        get() = isCanvasOpen && !isPaused && !isLoading && error == null && phase == GamePhase.Drawing

    val token
        get() =
            AnalysisToken(
                sessionId = sessionId,
                roundId = roundId,
                editEpoch = editEpoch,
                drawingRevision = drawingRevision,
            )

    val averageRecognitionMs: Long?
        get() =
            roundResults
                .filter { it.outcome == RoundOutcome.RECOGNIZED }
                .takeIf { it.isNotEmpty() }
                ?.run { map { it.elapsedMilliseconds.toDouble() }.average().toLong() }
}

internal fun GameState.scoreAt(elapsedMs: Long): Int =
    format.scoreAt(
        basePoints = roundBaseScore,
        standardMs = selectedModel.defaultRoundDurationMs,
        roundMs = roundDurationMs,
        elapsedMs = elapsedMs,
    )

internal fun GameState.resultsForPlayer(index: Int) = roundResults.filter { it.playerIndex == index }

internal val GameState.roundTiming: ModelTiming
    get() = ModelTiming(firstDelayMs = firstGuessDelayMs, intervalMs = guessIntervalMs, durationMs = roundDurationMs)
