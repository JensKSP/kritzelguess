/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.game

import de.koehlerspeyer.games.kritzelguess.ml.DrawingDifficulty
import de.koehlerspeyer.games.kritzelguess.ml.ModelTiming
import kotlinx.coroutines.flow.MutableStateFlow

/** Keep the lineup and the shuffled round order separate from the last game until its replacement is ready. */
internal data class LocalGameStart(
    val players: List<String>,
    val mode: GameMode,
    val models: List<DrawingDifficulty> = mode.roundModels(),
)

/** Home-only configuration; active round state remains owned by the game. */
internal class GameSettings(
    private val state: MutableStateFlow<GameState>,
    private val timingProfiles: MutableMap<DrawingDifficulty, ModelTiming>,
    private val activate: (DrawingDifficulty) -> Unit,
) {
    val timePercent = MutableStateFlow(DEFAULT_TIME_PERCENT)
    private var isRestoredGame = false
    private val difficulties = mutableMapOf<GameFormat, GameMode>()

    fun restore(defaults: PlayDefaults) {
        timePercent.value = defaults.timePercent
        difficulties.putAll(defaults.modes)
        // A checkpoint can predate percentage timing. Keep its original limits until the next game.
        isRestoredGame = state.value.route == AppRoute.Game
        if (isRestoredGame) return
        setTimePercent(defaults.timePercent)
        state.value = state.value.copy(format = defaults.format)
        setGameMode(difficulties.getValue(defaults.format))
    }

    fun setTimePercent(percent: Int) {
        val current = state.value
        if (current.route != AppRoute.Home) return
        applyTimePercent(percent)
        state.value = current.withDifficulty(current.selectedModel, timingProfiles.getValue(current.selectedModel))
    }

    private fun applyTimePercent(percent: Int) {
        timingProfiles.replaceAll { model, timing -> timing.copy(durationMs = model.drawingTimeMs(percent)) }
        isRestoredGame = false
        timePercent.value = percent
    }

    fun prepareGame(players: List<String>, mode: GameMode): LocalGameStart {
        require(players.size in 1..MAX_PLAYERS)
        val isSolo = state.value.isAllYouCanDraw
        require(!isSolo || mode.fixedModel != null)
        return LocalGameStart(if (isSolo) players.take(1) else players.toList(), mode)
    }

    fun startState(start: LocalGameStart): GameState {
        if (isRestoredGame) applyTimePercent(timePercent.value)
        val model = start.models.first()
        return state.value
            .copy(players = start.players, gameMode = start.mode)
            .withDifficulty(model, timingProfiles.getValue(model))
    }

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
        if (current.route != AppRoute.Home) return
        if (current.isAllYouCanDraw && mode.fixedModel == null) return
        state.value = current.copy(gameMode = mode)
        val preview =
            mode.fixedModel ?: if (mode == GameMode.INCREASING) DrawingDifficulty.EASY else current.selectedModel
        if (preview != current.selectedModel) activate(preview)
    }
}
