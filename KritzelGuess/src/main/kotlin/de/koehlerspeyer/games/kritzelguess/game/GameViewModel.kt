/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.game

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import de.koehlerspeyer.games.kritzelguess.data.LabelCatalog
import de.koehlerspeyer.games.kritzelguess.drawing.DrawingDocument
import de.koehlerspeyer.games.kritzelguess.drawing.DrawingSnapshot
import de.koehlerspeyer.games.kritzelguess.drawing.finishRecording
import de.koehlerspeyer.games.kritzelguess.ml.AnalysisEngine
import de.koehlerspeyer.games.kritzelguess.ml.AnalysisRequest
import de.koehlerspeyer.games.kritzelguess.ml.ClassifierInfo
import de.koehlerspeyer.games.kritzelguess.ml.DrawingDifficulty
import de.koehlerspeyer.games.kritzelguess.ml.InferenceCallbacks
import de.koehlerspeyer.games.kritzelguess.ml.InferenceCoordinator
import de.koehlerspeyer.games.kritzelguess.ml.InferenceSampler
import de.koehlerspeyer.games.kritzelguess.ml.WritingDetection
import java.util.UUID
import java.util.concurrent.Executors
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExecutorCoroutineDispatcher
import kotlinx.coroutines.Job
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

@Suppress("TooManyFunctions") // ViewModel owns the small, explicit UI event surface.
internal class GameViewModel(
    val config: GameConfig,
    private val clock: MonotonicClock,
    private val createEngine: (InferenceMode, DrawingDifficulty) -> AnalysisEngine,
    private val workerDispatcherFactory: () -> CoroutineDispatcher = {
        Executors.newSingleThreadExecutor { task -> Thread(task, "KritzelGuess-inference") }.asCoroutineDispatcher()
    },
    private val sessionStore: LocalGameSessionStore? = null,
    val collectDrawing: suspend (String, DrawingSnapshot) -> Unit = { _, _ -> },
) : ViewModel() {

    private val restoredSession = sessionStore?.load()
    private val timingProfiles = gameTimingProfiles(config).apply { restoredSession?.run { putAll(timings) } }
    val document = DrawingDocument(config.brushWidth)
    private val reducer = GameReducer(config)
    private val mutableState = MutableStateFlow(restoredSession?.state ?: GameState(totalRounds = config.rounds))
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
    private val settings = GameSettings(mutableState, timingProfiles, ::activateModel)
    private var roundModels = restoredSession?.roundModels.orEmpty()
    private val usedTargets =
        restoredSession?.run { with(state) { (roundResults.map { it.target } + target).toMutableSet() } }
            ?: mutableSetOf()
    private var selectedMode = config.inferenceMode
    private var holds = ClockHolds()
    private val tickerJob: Job
    private val networkRound by lazy {
        NetworkRoundBridge(
            state = mutableState,
            clock = clock,
            document = document,
            reducer = reducer,
            callbacks =
                NetworkRoundCallbacks(
                    worker = { coordinator },
                    activate = ::activateModel,
                    resetPending = {
                        isPendingStart = false
                        isPendingAdvance = false
                        sampler.reset()
                    },
                    accept = ::acceptState,
                    synchronize = {
                        syncDocument()
                        syncResumedState()
                    },
                ),
        )
    }

    /** When a nearby round that waits out the host's longer pause resumes on this device, or null when none waits. */
    val networkResumeAtMs
        get() = networkRound.resumeAtMs

    init {
        restoredSession?.let { document.restore(it.drawing) }
        startWorker()
        tickerJob = viewModelScope.gameTicker {
            networkRound.tick()
            acceptState(reducer.tick(state.value, clock.nowMs()))
            sample()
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
        mutableState.value = state.value.copy(isLoading = networkRound.isPreparing, isDemo = info.isDemo)
        networkRound.workerReady()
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
        val failed = if (state.value.isNetworkGame) state.value else reducer.pause(state.value, clock.nowMs())
        mutableState.value =
            failed.copy(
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
                .newLocalSession(state.value, target, holds.isActivityResumed)
                .copy(localSessionId = UUID.randomUUID().toString())
        syncDocument()
    }

    fun startRound() {
        if (state.value.isNetworkGame) return
        acceptState(reducer.startRound(state.value, clock.nowMs()))
    }

    fun nextRound() {
        val isBlocked = state.value.isNetworkGame || !state.value.isTerminal
        if (isBlocked || state.value.isLoading || state.value.error != null) return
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

    private fun nextTarget(): String = nextGameTarget(availableTargetIds, usedTargets, state.value.target)

    /** Prepare a host-selected prompt and warm real inference before reporting readiness. */
    fun prepareNetworkRound(round: LocalMultiplayerRound) {
        val isUnsupported =
            !state.value.isLoading &&
                state.value.selectedModel == round.difficulty &&
                catalog?.run { round.targetId in ids } == false
        networkRound.prepare(round)
        if (isUnsupported) {
            fail(IllegalArgumentException("Multiplayer target is absent from the loaded label catalog"))
        }
    }

    fun startNetworkRound(localStartAtMs: Long): Boolean = networkRound.start(localStartAtMs)

    fun pauseNetworkRound(isCountingDown: Boolean = false) = networkRound.pause(isCountingDown)

    fun resumeNetworkRound(sharedStartMs: Long? = null) = networkRound.resume(sharedStartMs)

    fun leaveNetworkRound() {
        if (state.value.isNetworkGame) home()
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
        if (state.value.isNetworkGame) return
        val updated = reducer.skip(state.value, clock.nowMs())
        if (updated != state.value) {
            document.finish()
            document.invalidate()
            mutableState.value = updated
            syncDocument()
        }
    }

    fun setResumed(resumed: Boolean) {
        holds = holds.copy(isActivityResumed = resumed)
        if (!resumed) mutableState.value = holdOnLeave(state.value)
        if (!resumed && state.value.isNetworkGame) {
            finish()
            document.invalidate()
            syncDocument()
        }
        syncResumedState()
        if (!resumed && !state.value.isNetworkGame) saveSession()
    }

    private fun saveSession() {
        sessionStore?.save(
            state = state.value,
            drawing = document.snapshot(),
            models = roundModels,
            timings = timingProfiles,
        )
    }

    /** A game menu over the canvas, such as the end-game question, stops a local clock while it is open. */
    fun setMenuOpen(open: Boolean) {
        holds = holds.copy(isMenuOpen = open)
        syncResumedState()
    }

    fun continueRound() {
        if (!state.value.isResumeHeld) return
        mutableState.value = state.value.copy(isResumeHeld = false)
        syncResumedState()
    }

    private fun syncResumedState() {
        if (state.value.isNetworkGame && networkRound.isPaused) {
            return
        }
        val isShouldResume = isClockAllowed(state.value, holds)
        if (state.value.isPaused == !isShouldResume) return
        finish()
        document.invalidate()
        mutableState.value = reducer.setClockRunning(state.value, isShouldResume, clock.nowMs())
        syncDocument()
    }

    fun openPage(page: AppRoute) {
        if (page.isPage && state.value.route == AppRoute.Home) mutableState.value = state.value.copy(route = page)
    }

    fun clearSavedSession() = sessionStore?.clear()

    /**
     * Returns Home and ends the game. From a page only the route changes, so the model stays loaded for Play; a model
     * error shown over the page still ends everything, so its Home button dismisses it.
     */
    fun home() {
        if (state.value.route.isPage && state.value.error == null) {
            mutableState.value = state.value.copy(route = AppRoute.Home)
            return
        }
        holds = holds.copy(isMenuOpen = false)
        sessionStore?.clear()
        networkRound.reset()
        stopWorker()
        isPendingStart = false
        isPendingAdvance = false
        document.reset()
        mutableState.value = reducer.endGame(state.value).copy(isPaused = !holds.isActivityResumed)
        syncDocument()
    }

    fun setRoundDuration(durationMs: Long) = settings.setRoundDuration(durationMs)

    fun setModel(model: DrawingDifficulty) = settings.setModel(model)

    fun setFormat(format: GameFormat) = settings.setFormat(format)

    fun setGameMode(mode: GameMode) = settings.setGameMode(mode)

    private fun activateModel(model: DrawingDifficulty) {
        val timing = timingProfiles.getValue(model)
        mutableState.value = state.value.withDifficulty(model, timing)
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
            document.finishRecording(if (updated.isNetworkGame) networkRound.recordingEndAtMs() else clock.nowMs())
            val isLocalPlayer = !updated.isNetworkGame && updated.currentPlayerIndex == 0
            if (updated.phase == GamePhase.Recognized && !updated.isDemo && isLocalPlayer) {
                val snapshot = document.snapshot()
                viewModelScope.launch { collectDrawing(updated.target, snapshot) }
            }
            document.invalidate()
            syncDocument()
        }
    }

    private fun syncDocument() {
        mutableState.value = state.value.copy(drawingRevision = document.revision, editEpoch = document.editEpoch)
    }

    private fun sample() {
        val current = state.value
        if (current.isNetworkGame && !holds.isActivityResumed) return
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
