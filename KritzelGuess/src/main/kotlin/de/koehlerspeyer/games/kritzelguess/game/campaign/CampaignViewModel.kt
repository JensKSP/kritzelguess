/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.game.campaign

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import de.koehlerspeyer.games.kritzelguess.drawing.DrawingDocument
import de.koehlerspeyer.games.kritzelguess.game.GameConfig
import de.koehlerspeyer.games.kritzelguess.game.JourneyPicture
import de.koehlerspeyer.games.kritzelguess.game.MonotonicClock
import de.koehlerspeyer.games.kritzelguess.ml.DrawingDifficulty
import de.koehlerspeyer.games.kritzelguess.ml.EngineStatus
import de.koehlerspeyer.games.kritzelguess.ml.Recognizer
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val LOAD_RETRY_MS = 2_000L

/** The picture journey from the map to the paper. It shares the app's engine and keeps its own drawing and progress. */
@Suppress("TooManyFunctions") // One entry point for the journey's buttons, gestures and lifecycle.
internal class CampaignViewModel(
    private val recognizer: Recognizer,
    private val requireEngine: () -> Unit,
    store: CampaignStore,
    clock: MonotonicClock,
    config: GameConfig,
    /** Hears of the journey once it is read and after each saved picture, for the statistics and the collection. */
    private val onNews: suspend (JourneyNews) -> Unit = {},
) : ViewModel(), CampaignActions {
    private val mutableState = MutableStateFlow(CampaignUiState())
    val state: StateFlow<CampaignUiState> = mutableState.asStateFlow()
    private val journal = CampaignJournal(store)
    private val paper =
        CampaignPaper(
            recognizer = recognizer,
            config = config,
            clock = clock,
            scope = viewModelScope,
            publish = { attempt -> mutableState.update { it.copy(attempt = attempt) } },
        )
    val document: DrawingDocument
        get() = paper.document

    // What this window found on the paper or kept of it last. Only a change replaces the drawing in the journey.
    private var keptDrawing: UnfinishedDrawing? = null
    private var isOpen = false
    private var loading: Job? = null

    // The journey has been read, and no write has to finish before the player can go on.
    private val isReady
        get() = state.value.isLoaded && state.value.save != CampaignSave.Saving

    // The drawing on its way into the picture, until it is saved or the player leaves the paper.
    private var placing: Placement? = null

    // The picture from this paper could not be saved.
    private var isUnsaved = false

    private val drawnPlace
        get() = state.value.run { attempt?.place.takeIf { screen is CampaignScreen.Drawing } }

    init {
        viewModelScope.launch { recognizer.status.collect(::followEngine) }
    }

    private fun followEngine(status: EngineStatus) {
        mutableState.update { it.copy(engine = status.forJourney(), isDemo = status.isDemo) }
        paper.setEngineReady(status.forJourney() == CampaignEngine.Ready)
    }

    /** Reads the saved journey for Home, which shows it and can delete it. The engine stays as it is. */
    fun load() {
        if (!state.value.isLoaded && loading?.isActive != true) read()
    }

    /** Shows the map, or the [restored] screen if the process was killed there. Does nothing while already open. */
    fun open(restored: CampaignScreen? = null) {
        if (isOpen) return
        isOpen = true
        if (recognizer.status.value == EngineStatus.Stopped) requireEngine()
        // The player waits, so a journey that could not be read so far is tried again at once.
        if (state.value.isLoaded) restore(restored) else read { if (isOpen) restore(restored) }
    }

    private fun read(onRead: () -> Unit = {}) {
        loading?.cancel()
        loading = viewModelScope.launch {
            // A journey that cannot be read now may still be intact, so it is never replaced by an empty one.
            while (!journal.load()) {
                mutableState.update { it.copy(isUnreadable = true) }
                delay(LOAD_RETRY_MS)
            }
            mutableState.update { current ->
                current.copy(
                    isLoaded = true,
                    isUnreadable = false,
                    progress = journal.progress,
                )
            }
            onRead()
            write { onNews(JourneyNews(journal.progress)) }
        }
    }

    /** Keeps an unfinished drawing and stops looking at it. A picture that is being saved is still saved. */
    fun leave() {
        isOpen = false
        // The whole journey closes over an open paper only when Android closes the screen. The player may come back.
        if (state.value.isLoaded) moveTo(CampaignScreen.Map, isGivingUp = false)
    }

    fun setResumed(resumed: Boolean) {
        paper.setResumed(resumed)
        if (!resumed) keepUnfinished(isGivingUp = false)
        save()
    }

    private fun restore(screen: CampaignScreen?) {
        when (screen) {
            null,
            CampaignScreen.Map -> show(CampaignScreen.Map)

            is CampaignScreen.Scene -> showScene(screen.stopId)
            is CampaignScreen.Drawing -> restoreDrawing(screen.placeId)
        }
    }

    private fun restoreDrawing(placeId: String) {
        val place = journal.progress.openPlace(placeId)
        if (place == null) {
            show(CampaignScreen.Map)
        } else if (canOpen(place)) {
            openPaper(place)
        } else {
            showScene(CampaignRoute.stopOf(place).id)
        }
    }

    private fun showScene(stopId: String) {
        val stop = journal.progress.openStop(stopId)
        show(if (stop == null) CampaignScreen.Map else CampaignScreen.Scene(stop.id))
    }

    private fun show(screen: CampaignScreen) {
        placing = null
        mutableState.update { current ->
            current.copy(
                progress = journal.progress,
                screen = screen,
                landedPlaceId = null,
                celebration = null,
                save = if (current.save == CampaignSave.Failed) CampaignSave.Idle else current.save,
            )
        }
    }

    // Leaves the paper, if it is open, and keeps its drawing.
    private fun moveTo(screen: CampaignScreen, isGivingUp: Boolean = true) {
        keepUnfinished(isGivingUp)
        paper.close()
        if (screen is CampaignScreen.Scene) journal.update { it.copy(lastStopId = screen.stopId) }
        show(screen)
        save()
    }

    // Undo brings back the drawing that gave way to this blank paper. Android may close the app meanwhile, so that
    // drawing is kept until the player gives it up by leaving the paper.
    private fun keepUnfinished(isGivingUp: Boolean = true) {
        val place = drawnPlace ?: return
        paper.finish()
        val before = keptDrawing
        val drawing = paper.unfinished() ?: paper.attempt?.replaced?.takeIf { !isGivingUp }
        if (drawing == before) return
        keptDrawing = drawing
        journal.update { saved ->
            // Another window may have deleted the journey, which closes the later stops again, or drawn something new.
            // What the robot guessed here belongs to the lines on this paper only, and so does clearing them.
            val isOpen = saved.withReachedStops().openPlace(place.id) != null
            val hasNewInk = drawing != null && drawing.strokes != before?.strokes
            val isSameInk = saved.unfinished[place.id]?.strokes == before?.strokes
            if (isOpen && (hasNewInk || isSameInk)) saved.withUnfinished(place, drawing) else saved
        }
        mutableState.update { it.copy(progress = journal.progress) }
    }

    // A failed write of an unfinished drawing interrupts nobody. The next one includes it. Pictures from another window
    // come along.
    private fun save() = write {
        if (journal.save()) {
            mutableState.update { it.copy(progress = journal.progress) }
            leaveClosedPlace()
        }
    }

    // If another window deleted the journey, the later stops are closed again and can keep no drawing.
    private fun leaveClosedPlace() {
        val place = state.value.attempt?.place ?: return
        if (journal.progress.openPlace(place.id) != null) return
        paper.close()
        showScene(CampaignRoute.stopOf(place).id)
    }

    // Starts at once and finishes even if the journey is closed meanwhile.
    private fun write(block: suspend () -> Unit) {
        viewModelScope.launch(start = CoroutineStart.UNDISPATCHED) { withContext(NonCancellable) { block() } }
    }

    override fun openMap() {
        if (isReady) moveTo(CampaignScreen.Map)
    }

    override fun openStop(stopId: String) {
        if (isReady && journal.progress.openStop(stopId) != null) moveTo(CampaignScreen.Scene(stopId))
    }

    override fun draw(placeId: String) {
        val place = journal.progress.openPlace(placeId) ?: return
        val isInScene = state.value.screen == CampaignScreen.Scene(CampaignRoute.stopOf(place).id)
        if (isReady && isInScene && canOpen(place)) openPaper(place)
    }

    // Without the engine no new attempt starts, but a drawing that was begun stays within reach.
    private fun canOpen(place: CampaignPlace) =
        state.value.engine != CampaignEngine.Unavailable || place.id in journal.progress.unfinished

    private fun openPaper(place: CampaignPlace) {
        val drawing = journal.progress.unfinished[place.id]
        isUnsaved = false
        journal.update { it.copy(lastStopId = CampaignRoute.stopOf(place).id, lastPlaceId = place.id) }
        show(CampaignScreen.Drawing(place.id))
        paper.open(journal.progress.chosen(place, drawing?.promptId, drawing?.level), drawing)
        keptDrawing = paper.unfinished()
    }

    override fun chooseLevel(level: DrawingDifficulty) = paper.choose(level)

    override fun startDrawing() {
        val place = paper.attempt?.place ?: return
        // Whoever draws a hidden extra has not chosen a level.
        if (!place.isExtra) journal.update { it.copy(level = place.level) }
        paper.start()
    }

    override fun begin(x: Float, y: Float) = paper.begin(x, y)

    override fun point(x: Float, y: Float) = paper.point(x, y)

    override fun finish() = paper.finish()

    override fun undo() = paper.undo()

    override fun clear() = paper.clear()

    override fun toggleEraser() = paper.toggleEraser()

    override fun finishDrawing() = paper.check()

    override fun closeHelp() = paper.closeHelp()

    override fun showExample(isShown: Boolean) = paper.setExampleShown(isShown)

    override fun keepDrawing() = paper.goOn()

    override fun useMyDrawing() {
        if (!state.value.isDemo) placeOnScene()
    }

    override fun placeDrawing() {
        if (state.value.attempt?.isGuessed == true) placeOnScene()
    }

    private fun placeOnScene() {
        val place = drawnPlace?.takeIf { isReady && state.value.save == CampaignSave.Idle } ?: return
        keepUnfinished()
        // Blank paper cannot fill a place.
        val drawing = paper.unfinished() ?: return
        val isGuessed = drawing.guessedStrokes != null
        val placed =
            PlacedDrawing(
                promptId = drawing.promptId,
                strokes = drawing.strokes,
                outcome = if (isGuessed) PlacementOutcome.Guessed else PlacementOutcome.Chosen,
                stars = state.value.attempt?.stars ?: 0,
            )
        val news = JourneyPicture(place.promptId, place.pool, drawnMs = state.value.attempt?.drawnMs)
        paper.hide()
        savePlacement(Placement(place = place, drawing = placed, news = news.takeIf { isGuessed }))
    }

    private fun savePlacement(placement: Placement) {
        placing = placement
        mutableState.update { it.copy(save = CampaignSave.Saving) }
        write {
            var before = journal.progress
            val isStored = journal.commit { saved ->
                // Another window may have finished the picture, or deleted the journey, which closes the later stops.
                before = saved.withReachedStops()
                val isOpen = before.openPlace(placement.place.id) != null
                if (isOpen) saved.withPlaced(placement.place, placement.drawing) else saved
            }
            finishPlacing(placement, before.takeIf { isStored })
            if (isStored) onNews(JourneyNews(journal.progress, placement.place, placement.news))
        }
    }

    // [before] is the journey without this picture, or null if it could not be saved.
    private fun finishPlacing(placement: Placement, before: CampaignProgress?) {
        // The player may have left the journey meanwhile. Then the scene shows the picture on the next visit.
        val isWaiting = placing === placement
        val save = if (before != null || !isWaiting) CampaignSave.Idle else CampaignSave.Failed
        mutableState.update { it.copy(save = save) }
        if (!isWaiting) {
            mutableState.update { it.copy(progress = journal.progress) }
        } else if (before != null) {
            paper.close()
            showLanding(placement.place, before)
        } else {
            isUnsaved = true
        }
    }

    // The scene with what has just come into it.
    private fun showLanding(place: CampaignPlace, before: CampaignProgress) {
        showScene(CampaignRoute.stopOf(place).id)
        mutableState.update { current ->
            current.copy(
                landedPlaceId = place.id.takeIf { it in journal.progress.placed },
                celebration = celebration(place, before = before, after = journal.progress),
            )
        }
    }

    override fun back(): Boolean {
        val screen = state.value.screen
        if (isReady) {
            when (screen) {
                CampaignScreen.Map -> Unit
                is CampaignScreen.Scene -> moveTo(CampaignScreen.Map)
                is CampaignScreen.Drawing -> state.value.attempt?.let(::returnToScene)
            }
        }
        return screen != CampaignScreen.Map
    }

    // What the robot knows belongs into the picture. If the device has no room for that, the drawing waits on its paper
    // as before, and nobody is stuck here.
    private fun returnToScene(attempt: CampaignAttempt) {
        val inPicture = journal.progress.placed[attempt.place.id]?.strokes
        if (attempt.isGuessed && !isUnsaved && document.snapshot().strokesToKeep() != inPicture) {
            placeOnScene()
        } else {
            moveTo(CampaignScreen.Scene(CampaignRoute.stopOf(attempt.place).id))
        }
    }

    override fun retrySave() {
        if (state.value.save == CampaignSave.Failed) placing?.let(::savePlacement)
    }

    /** A drawing that could not be saved stays on its paper for another try. */
    override fun cancelSave() {
        if (state.value.save != CampaignSave.Failed) return
        mutableState.update { it.copy(save = CampaignSave.Idle) }
        if (placing != null) paper.show()
        placing = null
    }

    override fun retryEngine() {
        if (state.value.engine != CampaignEngine.Ready) requireEngine()
    }

    override fun closeCelebration() = mutableState.update { it.copy(celebration = null) }
}

private data class Placement(
    val place: CampaignPlace,
    val drawing: PlacedDrawing,
    /** Null for a drawing that the robot does not know. */
    val news: JourneyPicture?,
)

private val EngineStatus.isDemo
    get() = this is EngineStatus.Ready && info.isDemo

private fun EngineStatus.forJourney() =
    when (this) {
        // Opening the journey starts a stopped engine.
        EngineStatus.Stopped,
        EngineStatus.Loading -> CampaignEngine.Loading
        is EngineStatus.Ready -> if (info.isDemo) CampaignEngine.Unavailable else CampaignEngine.Ready
        is EngineStatus.Failed -> CampaignEngine.Unavailable
    }
