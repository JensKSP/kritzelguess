/*
 * Copyright (c) 2026 Jens Köhler <jens+turbodoodle@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package com.turbodoodle.game.game

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.turbodoodle.game.data.LabelCatalog
import com.turbodoodle.game.data.TargetRepository
import com.turbodoodle.game.drawing.DrawingDocument
import com.turbodoodle.game.ml.*
import java.util.concurrent.Executors
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

private const val STATE_TICK_INTERVAL_MS = 50L

@Suppress("TooManyFunctions") // ViewModel owns the small, explicit UI event surface.
class GameViewModel(
    val config: GameConfig,
    private val clock: MonotonicClock,
    private val createEngine: (InferenceMode, DoodleModel) -> AnalysisEngine,
    private val workerDispatcherFactory: () -> CoroutineDispatcher = {
        Executors.newSingleThreadExecutor { task -> Thread(task, "TurboDoodle-inference") }.asCoroutineDispatcher()
    },
) : ViewModel() {
    private data class TimingProfile(var firstDelayMs: Long, var intervalMs: Long, var durationMs: Long)

    private val timingProfiles =
        DoodleModel.entries
            .associateWith { model ->
                if (model == DoodleModel.QUICK_DRAW_345)
                    TimingProfile(config.firstGuessDelayMs, config.guessIntervalMs, config.roundDurationMs)
                else
                    TimingProfile(
                        model.defaultFirstGuessDelayMs,
                        model.defaultGuessIntervalMs,
                        model.defaultRoundDurationMs,
                    )
            }
            .toMutableMap()
    val document = DrawingDocument(config.brushWidth)
    private val reducer = GameReducer(config)
    private val mutableState =
        MutableStateFlow(
            GameState(
                totalRounds = config.rounds,
                firstGuessDelayMs = config.firstGuessDelayMs,
                guessIntervalMs = config.guessIntervalMs,
                roundDurationMs = config.roundDurationMs,
                remainingScore = config.maximumScore,
            ),
        )
    val state = mutableState.asStateFlow()
    var catalog: LabelCatalog? = null
        private set

    private var targets: TargetRepository? = null
    private var availableTargetIds: List<String> = emptyList()
    private var coordinator: InferenceCoordinator? = null
    private val sampler = InferenceSampler(config.sampleIntervalMs)
    private var retirement: Job? = null
    private var workerGeneration = 0L
    private var pendingStart = false
    private var pendingAdvance = false
    private var roundModels: List<DoodleModel> = emptyList()
    private val usedTargets = mutableSetOf<String>()
    private var selectedMode = config.inferenceMode
    private var activityResumed = false
    private val tickerJob: Job

    init {
        startWorker()
        tickerJob = viewModelScope.launch {
            while (isActive) {
                delay(STATE_TICK_INTERVAL_MS)
                acceptState(reducer.tick(state.value, clock.nowMs()))
                sample()
            }
        }
    }

    private fun startWorker() {
        stopWorker()
        val generation = workerGeneration
        val previousWorker = retirement
        val mode = selectedMode
        val model = state.value.selectedModel
        mutableState.value = state.value.copy(loading = true, error = null, allowDemo = false)
        syncResumedState()
        val dispatcher = workerDispatcherFactory()
        coordinator =
            InferenceCoordinator(
                dispatcher,
                Dispatchers.Main.immediate,
                create = {
                    previousWorker?.join()
                    createEngine(mode, model)
                },
                onReady = { info ->
                    if (generation == workerGeneration) {
                        catalog = info.catalog
                        val targetIds =
                            config.targetAllowlist?.let { allowlist ->
                                info.catalog.ids.filter { it in allowlist }
                            } ?: info.catalog.ids
                        require(targetIds.isNotEmpty()) {
                            "The configured drawing catalogue has no classes supported by the loaded model"
                        }
                        availableTargetIds = targetIds
                        targets = TargetRepository(targetIds)
                        mutableState.value = state.value.copy(loading = false, demo = info.demo)
                        syncResumedState()
                        if (pendingStart) {
                            pendingStart = false
                            newSession()
                        } else if (pendingAdvance) {
                            pendingAdvance = false
                            advanceRound()
                        } else if (state.value.route == AppRoute.Game && state.value.target !in info.catalog.ids) {
                            fail(IllegalStateException("Current target is absent from the loaded label catalog"))
                        }
                    }
                },
                onResult = { request, result ->
                    if (generation == workerGeneration) {
                        val old = state.value
                        val updated =
                            reducer.analysis(
                                old,
                                request.token,
                                result.predictions,
                                result.writing == WritingDetection.Detected,
                                clock.nowMs(),
                            )
                        if (updated != old) {
                            acceptState(
                                updated.copy(writingUnavailable = result.writing == WritingDetection.Unavailable),
                            )
                        }
                    }
                },
                onError = { if (generation == workerGeneration) fail(it) },
                releaseDispatcher = { (dispatcher as? ExecutorCoroutineDispatcher)?.close() },
            )
    }

    private fun stopWorker() {
        workerGeneration++
        coordinator?.let {
            it.stop()
            retirement = it.completion
        }
        coordinator = null
        sampler.reset()
    }

    private fun fail(error: Throwable) {
        document.finish()
        document.invalidate()
        mutableState.value =
            reducer
                .pause(state.value, clock.nowMs())
                .copy(
                    loading = false,
                    error = error.message ?: error.javaClass.simpleName,
                    allowDemo = state.value.route == AppRoute.Home || pendingStart || pendingAdvance,
                )
        syncDocument()
        coordinator?.stop()
    }

    fun retry() {
        if (state.value.error == null) return
        mutableState.value = state.value.copy(error = null)
        document.invalidate()
        syncDocument()
        startWorker()
    }

    fun continueInDemo() {
        if (!state.value.allowDemo) return
        selectedMode = InferenceMode.MOCK
        retry()
    }

    fun playAgain() {
        if (state.value.loading || (state.value.route == AppRoute.Game && state.value.phase != GamePhase.GameComplete))
            return
        roundModels =
            when (state.value.gameMode) {
                GameMode.EASY -> List(config.rounds) { DoodleModel.QUICK_DRAW_100 }
                GameMode.MEDIUM -> List(config.rounds) { DoodleModel.QUICK_DRAW_200 }
                GameMode.DIFFICULT -> List(config.rounds) { DoodleModel.QUICK_DRAW_345 }
                GameMode.INCREASING ->
                    listOf(
                        DoodleModel.QUICK_DRAW_100,
                        DoodleModel.QUICK_DRAW_200,
                        DoodleModel.QUICK_DRAW_345,
                    )
                GameMode.RANDOM -> DoodleModel.entries.shuffled()
            }
        val first = roundModels.first()
        if (coordinator == null || state.value.error != null || state.value.selectedModel != first) {
            pendingStart = true
            activateModel(first)
        } else newSession()
    }

    private fun newSession() {
        document.reset()
        sampler.reset()
        usedTargets.clear()
        // A fresh shuffled bag per game guarantees no repeated prompt inside the session.
        targets = TargetRepository(availableTargetIds)
        val target = requireNotNull(targets).nextTarget()
        usedTargets += target
        mutableState.value =
            reducer
                .startGame(
                    state.value,
                    target,
                    state.value.firstGuessDelayMs,
                    state.value.guessIntervalMs,
                    state.value.roundDurationMs,
                    state.value.selectedModel.maximumScore,
                )
                .copy(paused = !activityResumed)
        syncDocument()
    }

    fun startRound() {
        acceptState(reducer.startRound(state.value, clock.nowMs()))
    }

    fun nextRound() {
        if (!state.value.terminal) return
        if (state.value.currentRound >= config.rounds) {
            advanceRound()
            return
        }
        val model = roundModels.getOrElse(state.value.currentRound) { state.value.selectedModel }
        if (model != state.value.selectedModel) {
            pendingAdvance = true
            activateModel(model)
        } else advanceRound()
    }

    private fun advanceRound() {
        val model = roundModels.getOrElse(state.value.currentRound) { state.value.selectedModel }
        val candidates = availableTargetIds.filter { it !in usedTargets }
        val target =
            if (state.value.currentRound < config.rounds) TargetRepository(candidates).nextTarget()
            else state.value.target
        usedTargets += target
        document.reset()
        sampler.reset()
        val timing = timingProfiles.getValue(model)
        val next =
            reducer.nextRound(
                state.value,
                target,
                model,
                timing.firstDelayMs,
                timing.intervalMs,
                timing.durationMs,
                model.maximumScore,
            )
        mutableState.value =
            if (next.phase == GamePhase.WaitingToDraw) reducer.startRound(next, clock.nowMs()) else next
        syncDocument()
    }

    fun begin(x: Float, y: Float) {
        if (state.value.drawingEnabled && document.begin(x, y, clock.nowMs())) changed()
    }

    fun point(x: Float, y: Float) {
        if (state.value.drawingEnabled && document.append(x, y, clock.nowMs())) changed()
    }

    private fun changed() {
        mutableState.value = reducer.drawingChanged(state.value, clock.nowMs())
        syncDocument()
    }

    fun finish() {
        if (document.hasActiveStroke) {
            document.finish()
            syncDocument()
        }
    }

    fun undo() {
        if (state.value.drawingEnabled && document.undo()) {
            mutableState.value = reducer.edit(state.value, clock.nowMs())
            syncDocument()
        }
    }

    fun clear() {
        if (state.value.drawingEnabled && document.clear()) {
            mutableState.value = reducer.edit(state.value, clock.nowMs())
            syncDocument()
        }
    }

    fun skip() {
        val updated = reducer.skip(state.value, clock.nowMs())
        if (updated != state.value) {
            document.finish()
            document.invalidate()
            mutableState.value = updated
            syncDocument()
        }
    }

    fun setResumed(resumed: Boolean) {
        activityResumed = resumed
        syncResumedState()
    }

    private fun syncResumedState() {
        // Lifecycle callbacks must not restart the clock while a retry is still loading.
        val shouldResume = activityResumed && !state.value.loading && state.value.error == null
        if (state.value.paused == !shouldResume) return
        finish()
        document.invalidate()
        mutableState.value =
            if (shouldResume) reducer.resume(state.value, clock.nowMs()) else reducer.pause(state.value, clock.nowMs())
        syncDocument()
    }

    fun help() {
        if (state.value.route == AppRoute.Home) mutableState.value = state.value.copy(route = AppRoute.Help)
    }

    fun about() {
        if (state.value.route == AppRoute.Home) mutableState.value = state.value.copy(route = AppRoute.About)
    }

    fun home() {
        stopWorker()
        pendingStart = false
        pendingAdvance = false
        document.reset()
        mutableState.value = reducer.endGame(state.value).copy(paused = !activityResumed)
        syncDocument()
    }

    fun setGuessTiming(firstDelayMs: Long, intervalMs: Long) {
        if (state.value.route != AppRoute.Home) return
        require(firstDelayMs >= 0 && intervalMs > 0)
        mutableState.value =
            state.value.copy(
                firstGuessDelayMs = firstDelayMs,
                guessIntervalMs = intervalMs,
                nextGuessAtMs = firstDelayMs,
            )
        timingProfiles.getValue(state.value.selectedModel).apply {
            this.firstDelayMs = firstDelayMs
            this.intervalMs = intervalMs
        }
    }

    fun setRoundDuration(durationMs: Long) {
        if (state.value.route != AppRoute.Home) return
        require(durationMs in 30000..120000)
        mutableState.value = state.value.copy(roundDurationMs = durationMs, roundTimeLeftMs = durationMs)
        timingProfiles.getValue(state.value.selectedModel).durationMs = durationMs
    }

    fun setModel(model: DoodleModel) {
        if (state.value.route != AppRoute.Home || state.value.selectedModel == model) return
        activateModel(model)
    }

    fun setGameMode(mode: GameMode) {
        if (state.value.route != AppRoute.Home || state.value.gameMode == mode) return
        mutableState.value = state.value.copy(gameMode = mode)
        val preview =
            when (mode) {
                GameMode.EASY -> DoodleModel.QUICK_DRAW_100
                GameMode.MEDIUM -> DoodleModel.QUICK_DRAW_200
                GameMode.DIFFICULT -> DoodleModel.QUICK_DRAW_345
                GameMode.INCREASING -> DoodleModel.QUICK_DRAW_100
                GameMode.RANDOM -> state.value.selectedModel
            }
        if (preview != state.value.selectedModel) activateModel(preview)
    }

    private fun activateModel(model: DoodleModel) {
        val timing = timingProfiles.getValue(model)
        mutableState.value =
            state.value.copy(
                selectedModel = model,
                firstGuessDelayMs = timing.firstDelayMs,
                guessIntervalMs = timing.intervalMs,
                nextGuessAtMs = timing.firstDelayMs,
                roundDurationMs = timing.durationMs,
                roundTimeLeftMs = timing.durationMs,
                roundMaximumScore = model.maximumScore,
                remainingScore = model.maximumScore,
            )
        selectedMode = config.inferenceMode
        startWorker()
    }

    private fun acceptState(updated: GameState) {
        val becameTerminal =
            !state.value.terminal &&
                state.value.phase != GamePhase.GameComplete &&
                (updated.terminal || updated.phase == GamePhase.GameComplete)
        mutableState.value = updated
        if (becameTerminal) {
            document.finish()
            document.invalidate()
            syncDocument()
        }
    }

    private fun syncDocument() {
        mutableState.value = state.value.copy(drawingRevision = document.revision, editEpoch = document.editEpoch)
    }

    private fun sample() {
        val current = state.value
        if (!current.drawingEnabled || current.phase != GamePhase.Drawing || document.isEmpty) return
        val worker = coordinator ?: return
        val now = clock.nowMs()
        if (worker.isBusy || !sampler.due(now, current.token)) return
        val request = AnalysisRequest(current.token, document.snapshot())
        if (worker.submit(request)) sampler.submitted(now, current.token)
    }

    override fun onCleared() {
        // Cancel explicitly as well as relying on viewModelScope's lifecycle hook so
        // no scheduled clock tick can outlive this ViewModel.
        tickerJob.cancel()
        stopWorker()
    }
}
