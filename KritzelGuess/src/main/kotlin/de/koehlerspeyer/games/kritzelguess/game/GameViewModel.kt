/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.game

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import de.koehlerspeyer.games.kritzelguess.data.LabelCatalog
import de.koehlerspeyer.games.kritzelguess.data.TargetRepository
import de.koehlerspeyer.games.kritzelguess.data.labelKey
import de.koehlerspeyer.games.kritzelguess.drawing.DrawingDocument
import de.koehlerspeyer.games.kritzelguess.ml.AnalysisEngine
import de.koehlerspeyer.games.kritzelguess.ml.AnalysisRequest
import de.koehlerspeyer.games.kritzelguess.ml.ClassifierInfo
import de.koehlerspeyer.games.kritzelguess.ml.DrawingDifficulty
import de.koehlerspeyer.games.kritzelguess.ml.InferenceCallbacks
import de.koehlerspeyer.games.kritzelguess.ml.InferenceCoordinator
import de.koehlerspeyer.games.kritzelguess.ml.InferenceSampler
import de.koehlerspeyer.games.kritzelguess.ml.ModelTiming
import de.koehlerspeyer.games.kritzelguess.ml.WritingDetection
import java.util.concurrent.Executors
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExecutorCoroutineDispatcher
import kotlinx.coroutines.Job
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

private const val STATE_TICK_INTERVAL_MS = 50L

@Suppress("TooManyFunctions") // ViewModel owns the small, explicit UI event surface.
internal class GameViewModel(
    val config: GameConfig,
    private val clock: MonotonicClock,
    private val createEngine: (InferenceMode, DrawingDifficulty) -> AnalysisEngine,
    private val workerDispatcherFactory: () -> CoroutineDispatcher = {
        Executors.newSingleThreadExecutor { task -> Thread(task, "KritzelGuess-inference") }.asCoroutineDispatcher()
    },
) : ViewModel() {

    private val timingProfiles =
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
    val document = DrawingDocument(config.brushWidth)
    private val reducer = GameReducer(config)
    private val mutableState =
        MutableStateFlow(
            GameState(
                totalRounds = config.rounds,
            ),
        )
    val state = mutableState.asStateFlow()
    var catalog: LabelCatalog? = null
        private set

    private var availableTargetIds: List<String> = emptyList()
    private var coordinator: InferenceCoordinator? = null
    private val sampler = InferenceSampler(config.sampleIntervalMs)
    private var retirement: Job? = null
    private var workerGeneration = 0L
    private var isPendingStart = false
    private var isPendingAdvance = false
    private val difficulties = mutableMapOf<GameFormat, GameMode>()
    private var roundModels: List<DrawingDifficulty> = emptyList()
    private val usedTargets = mutableSetOf<String>()
    private var selectedMode = config.inferenceMode
    private var isActivityResumed = false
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
        mutableState.value = state.value.copy(isLoading = true, error = null, isDemoAllowed = false)
        syncResumedState()
        val dispatcher = workerDispatcherFactory()
        coordinator =
            InferenceCoordinator(
                workerDispatcher = dispatcher,
                callbackDispatcher = Dispatchers.Main.immediate,
                create = {
                    previousWorker?.join()
                    createEngine(mode, model)
                },
                releaseDispatcher = { (dispatcher as? ExecutorCoroutineDispatcher)?.close() },
                callbacks =
                    InferenceCallbacks(
                        onReady = { info ->
                            if (generation == workerGeneration) {
                                workerReady(info)
                            }
                        },
                        onResult = { request, result ->
                            if (generation == workerGeneration) {
                                val old = state.value
                                val updated =
                                    reducer.analysis(
                                        state = old,
                                        token = request.token,
                                        predictions = result.predictions,
                                        writingDetected = result.writing == WritingDetection.Detected,
                                        now = clock.nowMs(),
                                    )
                                if (updated != old) {
                                    acceptState(
                                        updated.copy(
                                            isWritingUnavailable = result.writing == WritingDetection.Unavailable,
                                        ),
                                    )
                                }
                            }
                        },
                        onError = { if (generation == workerGeneration) fail(it) },
                    ),
            )
    }

    private fun workerReady(info: ClassifierInfo) {
        catalog = info.catalog
        val targetIds =
            config.targetAllowlist?.let { allowlist ->
                info.catalog.ids.filter { it in allowlist }
            } ?: info.catalog.ids
        require(targetIds.isNotEmpty()) {
            "The configured drawing catalogue has no classes supported by the loaded model"
        }
        availableTargetIds = targetIds
        mutableState.value = state.value.copy(isLoading = false, isDemo = info.isDemo)
        syncResumedState()
        if (isPendingStart) {
            isPendingStart = false
            newSession()
        } else if (isPendingAdvance) {
            isPendingAdvance = false
            advanceRound()
        } else if (state.value.route == AppRoute.Game && state.value.target !in info.catalog.ids) {
            fail(IllegalStateException("Current target is absent from the loaded label catalog"))
        }
    }

    private fun stopWorker() {
        workerGeneration++
        coordinator?.let { worker ->
            worker.stop()
            retirement = worker.completion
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
                    isLoading = false,
                    error = error.message ?: error.javaClass.simpleName,
                    isDemoAllowed = state.value.route == AppRoute.Home || isPendingStart || isPendingAdvance,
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
        if (!state.value.isDemoAllowed) return
        selectedMode = InferenceMode.MOCK
        retry()
    }

    fun playAgain(players: List<String> = state.value.players) {
        if (
            state.value.isLoading || state.value.route == AppRoute.Game && state.value.phase != GamePhase.GameComplete
        ) {
            return
        }
        require(players.size in 1..MAX_PLAYERS)
        val activePlayers = if (state.value.isAllYouCanDraw) players.take(1) else players.toList()
        mutableState.value = state.value.copy(players = activePlayers)
        roundModels = state.value.gameMode.roundModels()
        val first = roundModels.first()
        if (coordinator == null || state.value.error != null || state.value.selectedModel != first) {
            isPendingStart = true
            activateModel(first)
        } else {
            newSession()
        }
    }

    private fun newSession() {
        document.reset()
        sampler.reset()
        usedTargets.clear()
        val target = nextTarget()
        mutableState.value =
            reducer
                .startGame(
                    previous = state.value,
                    target = target,
                    maximumScore = state.value.selectedModel.maximumScore,
                    timing =
                        reducer.defaultTiming.copy(
                            firstDelayMs = state.value.firstGuessDelayMs,
                            intervalMs = state.value.guessIntervalMs,
                            durationMs = state.value.roundDurationMs,
                        ),
                )
                .copy(isPaused = !isActivityResumed)
        syncDocument()
    }

    fun startRound() {
        acceptState(reducer.startRound(state.value, clock.nowMs()))
    }

    fun nextRound() {
        if (!state.value.isTerminal || state.value.isLoading || state.value.error != null) return
        if (state.value.areAllTurnsFinished) {
            advanceRound()
            return
        }
        val model = roundModels.getOrElse(state.value.nextRoundNumber - 1) { state.value.selectedModel }
        if (model != state.value.selectedModel) {
            isPendingAdvance = true
            activateModel(model)
        } else {
            advanceRound()
        }
    }

    private fun advanceRound() {
        val model = roundModels.getOrElse(state.value.nextRoundNumber - 1) { state.value.selectedModel }
        val target = if (state.value.areAllTurnsFinished) state.value.target else nextTarget()
        document.reset()
        sampler.reset()
        val timing = timingProfiles.getValue(model)
        val next =
            reducer.nextRound(
                state = state.value,
                target = target,
                model = model,
                maximumScore = model.maximumScore,
                timing =
                    state.value.roundTiming.copy(
                        firstDelayMs = timing.firstDelayMs,
                        intervalMs = timing.intervalMs,
                        durationMs = timing.durationMs,
                    ),
            )
        mutableState.value =
            if (next.phase == GamePhase.WaitingToDraw && !next.isMultiplayer) {
                reducer.startRound(next, clock.nowMs())
            } else {
                next
            }
        syncDocument()
    }

    private fun nextTarget(): String {
        // Match equivalent IDs across catalogues. Once a pool is exhausted a new cycle can begin.
        val unused = availableTargetIds.filter { labelKey(it) !in usedTargets }
        val candidates = unused.ifEmpty {
            usedTargets.clear()
            availableTargetIds
        }
        val target = TargetRepository(candidates).nextTarget(previous = state.value.target)
        usedTargets += labelKey(target)
        return target
    }

    fun begin(x: Float, y: Float) {
        if (state.value.isDrawingEnabled && document.begin(x, y, clock.nowMs())) changed()
    }

    fun point(x: Float, y: Float) {
        if (state.value.isDrawingEnabled && document.append(x, y, clock.nowMs())) changed()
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
        if (state.value.isDrawingEnabled && document.undo()) {
            mutableState.value = reducer.edit(state.value, clock.nowMs())
            syncDocument()
        }
    }

    fun clear() {
        if (state.value.isDrawingEnabled && document.clear()) {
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
        isActivityResumed = resumed
        syncResumedState()
    }

    private fun syncResumedState() {
        // Lifecycle callbacks must not restart the clock while a retry is still loading.
        val isShouldResume = isActivityResumed && !state.value.isLoading && state.value.error == null
        if (state.value.isPaused == !isShouldResume) return
        finish()
        document.invalidate()
        mutableState.value =
            if (isShouldResume) {
                reducer.resume(state.value, clock.nowMs())
            } else {
                reducer.pause(state.value, clock.nowMs())
            }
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
        isPendingStart = false
        isPendingAdvance = false
        document.reset()
        mutableState.value = reducer.endGame(state.value).copy(isPaused = !isActivityResumed)
        syncDocument()
    }

    fun setRoundDuration(durationMs: Long) {
        if (state.value.route != AppRoute.Home) return
        require(durationMs in MIN_ROUND_DURATION_MS..MAX_ROUND_DURATION_MS)
        val updated = state.value.copy(roundDurationMs = durationMs, roundTimeLeftMs = durationMs)
        mutableState.value = updated.copy(remainingScore = updated.roundMaximumScore)
        timingProfiles[state.value.selectedModel] =
            timingProfiles.getValue(state.value.selectedModel).copy(durationMs = durationMs)
    }

    fun setModel(model: DrawingDifficulty) {
        if (state.value.route != AppRoute.Home || state.value.selectedModel == model) return
        activateModel(model)
    }

    fun setFormat(format: GameFormat) {
        val current = state.value
        if (current.route != AppRoute.Home || current.format == format) return
        val updated = current.copy(format = format)
        mutableState.value = updated.copy(remainingScore = updated.roundMaximumScore)
        difficulties[current.format] = current.gameMode
        setGameMode(difficulties[format] ?: GameMode.entries.first { it.fixedModel == current.selectedModel })
    }

    fun setGameMode(mode: GameMode) {
        val current = state.value
        if (current.route != AppRoute.Home || current.gameMode == mode) return
        if (current.isAllYouCanDraw && mode.fixedModel == null) return
        mutableState.value = current.copy(gameMode = mode)
        val preview =
            mode.fixedModel ?: if (mode == GameMode.INCREASING) DrawingDifficulty.EASY else current.selectedModel
        if (preview != current.selectedModel) activateModel(preview)
    }

    private fun activateModel(model: DrawingDifficulty) {
        val timing = timingProfiles.getValue(model)
        mutableState.value =
            state.value.copy(
                selectedModel = model,
                firstGuessDelayMs = timing.firstDelayMs,
                guessIntervalMs = timing.intervalMs,
                nextGuessAtMs = timing.firstDelayMs,
                roundDurationMs = timing.durationMs,
                roundTimeLeftMs = timing.durationMs,
                roundBaseScore = model.maximumScore,
                remainingScore =
                    state.value.format.scoreAt(
                        basePoints = model.maximumScore,
                        standardMs = model.defaultRoundDurationMs,
                        roundMs = timing.durationMs,
                    ),
            )
        selectedMode = config.inferenceMode
        startWorker()
    }

    private fun acceptState(updated: GameState) {
        val isBecameTerminal =
            !state.value.isTerminal &&
                state.value.phase != GamePhase.GameComplete &&
                (updated.isTerminal || updated.phase == GamePhase.GameComplete)
        mutableState.value = updated
        if (isBecameTerminal) {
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
        if (!current.isDrawingEnabled || current.phase != GamePhase.Drawing || document.isEmpty) return
        val worker = coordinator
        if (worker != null) {
            val now = clock.nowMs()
            val elapsed = RoundTransitions.elapsed(current, now)
            if (!worker.isBusy && sampler.due(now, current.token, guessDue = elapsed >= current.nextGuessAtMs)) {
                val request = AnalysisRequest(current.token.copy(sampledAtElapsedMs = elapsed), document.snapshot())
                if (worker.submit(request)) sampler.submitted(now, current.token)
            }
        }
    }

    override fun onCleared() {
        // Cancel explicitly as well as relying on viewModelScope's lifecycle hook so
        // no scheduled clock tick can outlive this ViewModel.
        tickerJob.cancel()
        stopWorker()
    }
}
