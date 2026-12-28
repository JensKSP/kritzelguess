/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.game

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import de.koehlerspeyer.games.kritzelguess.data.LabelCatalog
import de.koehlerspeyer.games.kritzelguess.drawing.DrawingSnapshot
import de.koehlerspeyer.games.kritzelguess.drawing.finishRecording
import de.koehlerspeyer.games.kritzelguess.ml.AnalysisEngine
import de.koehlerspeyer.games.kritzelguess.ml.ClassifierInfo
import de.koehlerspeyer.games.kritzelguess.ml.DrawingDifficulty
import de.koehlerspeyer.games.kritzelguess.ml.EngineStatus
import de.koehlerspeyer.games.kritzelguess.ml.InferenceCallbacks
import de.koehlerspeyer.games.kritzelguess.ml.RecognitionEngine
import de.koehlerspeyer.games.kritzelguess.ml.Recognizer
import java.util.UUID
import java.util.concurrent.Executors
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Job
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

@Suppress("TooManyFunctions") // ViewModel owns the small, explicit UI event surface.
internal class GameViewModel(
    val config: GameConfig,
    private val clock: MonotonicClock,
    createEngine: (InferenceMode, DrawingDifficulty) -> AnalysisEngine,
    workerDispatcherFactory: () -> CoroutineDispatcher = {
        Executors.newSingleThreadExecutor { task -> Thread(task, "KritzelGuess-inference") }.asCoroutineDispatcher()
    },
    private val sessionStore: LocalGameSessionStore? = null,
    val collectDrawing: suspend (String, DrawingSnapshot) -> Unit = { _, _ -> },
) : ViewModel() {

    private val restoredSession = sessionStore?.load()
    private val timingProfiles = gameTimingProfiles(config).apply { restoredSession?.run { putAll(timings) } }
    private val engine =
        RecognitionEngine(
            createEngine = createEngine,
            workerDispatcherFactory = workerDispatcherFactory,
            callbacks = InferenceCallbacks(onReady = ::engineReady, onError = ::engineFailed),
        )

    /** The app's one engine, for the picture journey's own paper. See [requireEngine]. */
    val recognizer: Recognizer = engine
    private val paper = DrawingSession(engine, config)
    val document = paper.document
    private val reducer = GameReducer(config)
    private val mutableState = MutableStateFlow(restoredSession?.state ?: GameState(totalRounds = config.rounds))
    val state = mutableState.asStateFlow()

    var catalog: LabelCatalog? = null
        private set

    private var availableTargetIds: List<String> = emptyList()
    private var pendingStart: LocalGameStart? = null
    private var isPendingAdvance = false
    private val settings = GameSettings(mutableState, timingProfiles, ::activateModel)
    val timePercent = settings.timePercent.asStateFlow()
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
            paper = paper,
            engine = engine,
            reducer = reducer,
            callbacks =
                NetworkRoundCallbacks(
                    activate = ::activateModel,
                    resetPending = {
                        dropPendingStart()
                        isPendingAdvance = false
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
        restoredSession?.let { paper.restore(it.drawing) }
        config.initialDefaults?.let(settings::restore)
        // Restoring a different difficulty already activated its engine.
        if (engine.status.value == EngineStatus.Stopped) startEngine()
        tickerJob = viewModelScope.gameTicker {
            networkRound.tick()
            acceptState(reducer.tick(state.value, clock.nowMs()))
            sample()
        }
    }

    private fun startEngine() {
        val model = pendingStart?.run { models.first() } ?: state.value.selectedModel
        mutableState.value = state.value.copy(isLoading = true, error = null, isDemoAllowed = false)
        syncResumedState()
        paper.forgetSamples()
        engine.start(selectedMode, model)
    }

    private fun engineReady(info: ClassifierInfo) {
        catalog = info.catalog
        availableTargetIds = config.targetsIn(info.catalog)
        mutableState.value = state.value.copy(isLoading = networkRound.isPreparing, isDemo = info.isDemo)
        networkRound.workerReady()
        syncResumedState()
        if (pendingStart != null) {
            newSession()
        } else if (isPendingAdvance) {
            isPendingAdvance = false
            advanceRound()
        } else if (state.value.route == AppRoute.Game && state.value.target !in info.catalog.ids) {
            engine.fail(IllegalStateException("Current target is absent from the loaded label catalog"))
        }
    }

    private fun engineFailed(error: Throwable) {
        document.finish()
        document.invalidate()
        val failed = if (state.value.isNetworkGame) state.value else reducer.pause(state.value, clock.nowMs())
        mutableState.value =
            failed.copy(
                isLoading = false,
                error = error.message ?: error.javaClass.simpleName,
                isDemoAllowed = state.value.route == AppRoute.Home || pendingStart != null || isPendingAdvance,
            )
        syncDocument()
    }

    fun retry() {
        if (state.value.error == null) return
        mutableState.value = state.value.copy(error = null)
        document.invalidate()
        syncDocument()
        startEngine()
    }

    /**
     * Readies the engine for the picture journey, which draws on its own paper while this game rests on Home. Call it
     * only while the journey is open. Any loaded difficulty will do, because each one ranks the whole catalog.
     */
    fun requireEngine() {
        // A start still waiting for its engine would open a game over the journey.
        dropPendingStart()
        val status = engine.status.value
        val isAvailable = status == EngineStatus.Loading || status is EngineStatus.Ready
        if (isAvailable && selectedMode == config.inferenceMode) return
        // The demo recognizes nothing. Try the configured model again, as the next game would.
        selectedMode = config.inferenceMode
        startEngine()
    }

    private fun dropPendingStart() {
        if (pendingStart == null) return
        pendingStart = null
        // The engine was loading for that start, whose difficulty can differ from the last published one.
        engine.stop()
    }

    fun continueInDemo() {
        if (!state.value.isDemoAllowed) return
        selectedMode = InferenceMode.MOCK
        retry()
    }

    fun playAgain(players: List<String> = state.value.players, mode: GameMode = state.value.gameMode) {
        if (
            state.value.isLoading || state.value.route == AppRoute.Game && state.value.phase != GamePhase.GameComplete
        ) {
            return
        }
        val start = settings.prepareGame(players, mode)
        pendingStart = start
        val isEngineUsable = engine.status.value != EngineStatus.Stopped && state.value.error == null
        if (!isEngineUsable || state.value.selectedModel != start.models.first()) {
            selectedMode = config.inferenceMode
            startEngine()
        } else {
            newSession()
        }
    }

    private fun newSession() {
        val start = checkNotNull(pendingStart)
        pendingStart = null
        roundModels = start.models
        paper.reset()
        usedTargets.clear()
        val target = nextTarget()
        mutableState.value =
            reducer
                .newLocalSession(settings.startState(start), target, holds.isActivityResumed)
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
        paper.reset()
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
            engine.fail(IllegalArgumentException("Multiplayer target is absent from the loaded label catalog"))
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

    // Less ink is another drawing, as after undo. What the robot thought of the old one no longer counts.
    private fun changed() {
        val now = clock.nowMs()
        mutableState.value =
            if (document.isEraser) reducer.edit(state.value, now) else reducer.drawingChanged(state.value, now)
        syncDocument()
    }

    fun toggleEraser() {
        if (state.value.isDrawingEnabled) document.selectEraser(!document.isEraser)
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
        if (state.value.isPractice && state.value.isDrawingEnabled && !document.hasActiveStroke) {
            practice(state.value.target)
            return
        }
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

    /** Start or repeat the selected prompt, or return to its preview with a null target. */
    fun practice(target: String?) {
        val current = state.value
        if (current.route != AppRoute.Profile || current.error != null) return
        paper.reset()
        mutableState.value = reducer.practice(current, target, clock.nowMs())
        syncDocument()
        // Returning Home after a match stops the engine. The real encoder ranks all 950 collection prompts.
        if (target != null && engine.status.value == EngineStatus.Stopped) startEngine()
    }

    fun clearSavedSession() = sessionStore?.clear()

    /**
     * Returns Home and ends the game. From a page only the route changes, so the model stays loaded for Play; a model
     * error shown over the page still ends everything, so its Home button dismisses it.
     */
    fun home() {
        if (state.value.isPractice && state.value.error == null) practice(null)
        if (state.value.route.isPage && state.value.error == null) {
            mutableState.value = state.value.copy(route = AppRoute.Home)
            return
        }
        holds = holds.copy(isMenuOpen = false)
        sessionStore?.clear()
        networkRound.reset()
        pendingStart = null
        isPendingAdvance = false
        paper.reset()
        mutableState.value = reducer.endGame(state.value).copy(isPaused = !holds.isActivityResumed)
        syncDocument()
        // Last, because whoever watches the engine may call for it again at once.
        engine.stop()
    }

    fun restorePlayDefaults(defaults: PlayDefaults) = settings.restore(defaults)

    fun setTimePercent(percent: Int) = settings.setTimePercent(percent)

    fun setRoundDuration(durationMs: Long) = settings.setRoundDuration(durationMs)

    fun setModel(model: DrawingDifficulty) = settings.setModel(model)

    fun setFormat(format: GameFormat) = settings.setFormat(format)

    fun setGameMode(mode: GameMode) = settings.setGameMode(mode)

    private fun activateModel(model: DrawingDifficulty) {
        val timing = timingProfiles.getValue(model)
        mutableState.value = state.value.withDifficulty(model, timing)
        selectedMode = config.inferenceMode
        startEngine()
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
            if (updated.isLocalCollectionWin) {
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
        paper.sample(state = current, now = clock.nowMs()) { request, result ->
            acceptState(
                reducer.applyAnalysis(state = state.value, request = request, result = result, now = clock.nowMs()),
            )
        }
    }

    override fun onCleared() {
        // Cancel explicitly as well as relying on viewModelScope's lifecycle hook so
        // no scheduled clock tick can outlive this ViewModel.
        tickerJob.cancel()
        engine.close()
    }
}
