/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.game

import de.koehlerspeyer.games.kritzelguess.ml.DrawingDifficulty
import de.koehlerspeyer.games.kritzelguess.ml.ModelTiming
import kotlinx.coroutines.flow.MutableStateFlow

/** Home-only configuration; active round state remains owned by the game. */
internal class GameSettings(
    private val state: MutableStateFlow<GameState>,
    private val timingProfiles: MutableMap<DrawingDifficulty, ModelTiming>,
    private val activate: (DrawingDifficulty) -> Unit,
) {
    private val difficulties = mutableMapOf<GameFormat, GameMode>()

    fun setRoundDuration(durationMs: Long) {
        if (state.value.route != AppRoute.Home) return
        require(durationMs in MIN_ROUND_DURATION_MS..MAX_ROUND_DURATION_MS)
        val updated = state.value.copy(roundDurationMs = durationMs, roundTimeLeftMs = durationMs)
        state.value = updated.copy(remainingScore = updated.roundMaximumScore)
        timingProfiles[state.value.selectedModel] =
            timingProfiles.getValue(state.value.selectedModel).copy(durationMs = durationMs)
    }

    fun setModel(model: DrawingDifficulty) {
        if (state.value.route != AppRoute.Home || state.value.selectedModel == model) return
        activate(model)
    }

    fun setFormat(format: GameFormat) {
        val current = state.value
        if (current.route != AppRoute.Home || current.format == format) return
        val updated = current.copy(format = format)
        state.value = updated.copy(remainingScore = updated.roundMaximumScore)
        difficulties[current.format] = current.gameMode
        setGameMode(difficulties[format] ?: GameMode.entries.first { it.fixedModel == current.selectedModel })
    }

    fun setGameMode(mode: GameMode) {
        val current = state.value
        if (current.route != AppRoute.Home || current.gameMode == mode) return
        if (current.isAllYouCanDraw && mode.fixedModel == null) return
        state.value = current.copy(gameMode = mode)
        val preview =
            mode.fixedModel ?: if (mode == GameMode.INCREASING) DrawingDifficulty.EASY else current.selectedModel
        if (preview != current.selectedModel) activate(preview)
    }
}
