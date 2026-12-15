/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.game

import de.koehlerspeyer.games.kritzelguess.data.LabelCatalog
import de.koehlerspeyer.games.kritzelguess.data.TargetRepository
import de.koehlerspeyer.games.kritzelguess.data.labelKey
import de.koehlerspeyer.games.kritzelguess.ml.DrawingDifficulty
import de.koehlerspeyer.games.kritzelguess.ml.ModelTiming

internal fun gameTimingProfiles(config: GameConfig): MutableMap<DrawingDifficulty, ModelTiming> =
    DrawingDifficulty.entries
        .associateWith { model ->
            if (model == DrawingDifficulty.HARD) {
                ModelTiming(
                    firstDelayMs = config.firstGuessDelayMs,
                    intervalMs = config.guessIntervalMs,
                    durationMs = config.roundDurationMs,
                )
            } else {
                ModelTiming(
                    firstDelayMs = model.defaultFirstGuessDelayMs,
                    intervalMs = model.defaultGuessIntervalMs,
                    durationMs = model.defaultRoundDurationMs,
                )
            }
        }
        .toMutableMap()

internal fun GameState.withDifficulty(model: DrawingDifficulty, timing: ModelTiming): GameState =
    copy(
        selectedModel = model,
        firstGuessDelayMs = timing.firstDelayMs,
        guessIntervalMs = timing.intervalMs,
        nextGuessAtMs = timing.firstDelayMs,
        roundDurationMs = timing.durationMs,
        roundTimeLeftMs = timing.durationMs,
        roundBaseScore = model.maximumScore,
        remainingScore =
            format.scoreAt(
                basePoints = model.maximumScore,
                standardMs = model.defaultRoundDurationMs,
                roundMs = timing.durationMs,
            ),
    )

internal fun GameConfig.targetsIn(catalog: LabelCatalog): List<String> {
    val ids = targetAllowlist?.let { allowed -> catalog.ids.filter { it in allowed } } ?: catalog.ids
    require(ids.isNotEmpty()) { "The configured drawing catalogue has no classes supported by the loaded model" }
    return ids
}

internal fun nextGameTarget(ids: List<String>, used: MutableSet<String>, previous: String): String {
    val unused = ids.filter { labelKey(it) !in used }
    val candidates = unused.ifEmpty {
        used.clear()
        ids
    }
    return TargetRepository(candidates).nextTarget(previous).also { used += labelKey(it) }
}

internal fun GameReducer.newLocalSession(state: GameState, target: String, isResumed: Boolean): GameState =
    startGame(
            previous = state,
            target = target,
            maximumScore = state.selectedModel.maximumScore,
            timing =
                defaultTiming.copy(
                    firstDelayMs = state.firstGuessDelayMs,
                    intervalMs = state.guessIntervalMs,
                    durationMs = state.roundDurationMs,
                ),
        )
        .copy(isPaused = !isResumed)

internal data class LocalMultiplayerRound(
    val targetId: String,
    val difficulty: DrawingDifficulty,
    val durationMs: Long,
    val number: Int,
    val totalRounds: Int,
    val format: GameFormat,
) {
    init {
        require(targetId.isNotBlank() && number > 0 && totalRounds > 0)
        require(durationMs in MIN_DRAWING_TIME_MS..MAX_ROUND_DURATION_MS)
    }
}

internal fun GameState.forNetworkRound(round: LocalMultiplayerRound): GameState =
    GameState(
        route = AppRoute.Game,
        target = round.targetId,
        selectedModel = round.difficulty,
        format = round.format,
        currentRound = round.number,
        totalRounds = round.totalRounds,
        sessionId = sessionId + 1,
        roundId = roundId + 1,
        editEpoch = editEpoch + 1,
        isPaused = isLoading,
        isLoading = isLoading,
        isDemo = isDemo,
        error = error,
        firstGuessDelayMs = round.difficulty.defaultFirstGuessDelayMs,
        guessIntervalMs = round.difficulty.defaultGuessIntervalMs,
        nextGuessAtMs = round.difficulty.defaultFirstGuessDelayMs,
        roundDurationMs = round.durationMs,
        roundTimeLeftMs = round.durationMs,
        roundBaseScore = round.difficulty.maximumScore,
        isNetworkGame = true,
    )
