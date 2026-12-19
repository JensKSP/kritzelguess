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
import de.koehlerspeyer.games.kritzelguess.game.MonotonicClock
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

    // The place whose paper shows. The preview keeps the attempt for the way back, but its drawing no longer changes.
    private val drawnPlace
        get() = state.value.run { attempt?.place.takeIf { screen is CampaignScreen.Drawing } }

    init {
        viewModelScope.launch { recognizer.status.collect(::followEngine) }
    }

    private fun followEngine(status: EngineStatus) {
        mutableState.update { it.copy(engine = status.forJourney(), isDemo = status.isDemo) }
        paper.setEngineReady(status.forJourney() == CampaignEngine.Ready)
    }

    /** Shows the map, or the [restored] screen if the process was killed there. Does nothing while already open. */
    fun open(restored: CampaignScreen? = null) {
        if (isOpen) return
        isOpen = true
        if (recognizer.status.value == EngineStatus.Stopped) requireEngine()
        if (state.value.isLoaded) {
            restore(restored)
            return
        }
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
                    hasOldFiles = journal.hasOldFiles,
                    progress = journal.progress,
                )
            }
            restore(restored)
        }
    }

    /** Keeps an unfinished drawing and stops looking at it. A picture that is being saved is still saved. */
    fun leave() {
        isOpen = false
        loading?.cancel()
        if (state.value.isLoaded) moveTo(CampaignScreen.Map)
    }

    fun setResumed(resumed: Boolean) {
        paper.setResumed(resumed)
        if (!resumed) keepUnfinished()
        save()
    }

    private fun restore(screen: CampaignScreen?) {
        when (screen) {
            null,
            CampaignScreen.Map -> show(CampaignScreen.Map)
            CampaignScreen.Passport -> show(CampaignScreen.Passport)
            is CampaignScreen.Scene -> showScene(screen.stopId)
            is CampaignScreen.Drawing -> restoreDrawing(screen.placeId, isBlankAllowed = true)
            // Without an unfinished drawing, the previewed one was already placed.
            is CampaignScreen.Preview -> restoreDrawing(screen.placeId, isBlankAllowed = false)
        }
    }

    private fun restoreDrawing(placeId: String, isBlankAllowed: Boolean) {
        val place = journal.progress.openPlace(placeId)
        if (place == null) {
            show(CampaignScreen.Map)
        } else if (canOpen(place) && (isBlankAllowed || place.id in journal.progress.unfinished)) {
            openPaper(place)
        } else {
            showScene(CampaignRoute.stopOf(place).id)
        }
    }

    private fun showScene(stopId: String) {
        val stop = journal.progress.openStop(stopId)
        show(if (stop == null) CampaignScreen.Map else CampaignScreen.Scene(stop.id))
    }

    private fun show(screen: CampaignScreen, preview: CampaignPreview? = null) {
        mutableState.update { current ->
            current.copy(
                progress = journal.progress,
                screen = screen,
                preview = preview,
                celebration = null,
                save = if (current.save == CampaignSave.Failed) CampaignSave.Idle else current.save,
            )
        }
    }

    // Leaves the paper, if it is open, and keeps its drawing.
    private fun moveTo(screen: CampaignScreen) {
        keepUnfinished()
        paper.close()
        if (screen is CampaignScreen.Scene) journal.update { it.copy(lastStopId = screen.stopId) }
        show(screen)
        save()
    }

    private fun keepUnfinished() {
        val place = drawnPlace ?: return
        paper.finish()
        val spent = paper.takeDaylight()
        if (spent > 0) journal.update { it.withDaylight(CampaignRoute.stopOf(place), spent) }
        val before = keptDrawing
        val drawing = paper.unfinished()
        if (drawing == before) return
        keptDrawing = drawing
        journal.update { saved ->
            // Another window may have deleted the journey, which closes the later places again, or drawn something new.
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

    // If another window deleted the journey, the later places are closed again and can keep no drawing.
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

    override fun openPassport() {
        if (isReady) moveTo(CampaignScreen.Passport)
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

    private fun openPaper(
        place: CampaignPlace,
        drawing: UnfinishedDrawing? = journal.progress.unfinished[place.id],
    ) {
        journal.update { it.copy(lastStopId = CampaignRoute.stopOf(place).id, lastPlaceId = place.id) }
        show(CampaignScreen.Drawing(place.id))
        paper.open(place, drawing, journal.progress.daylightUsedMs(CampaignRoute.stopOf(place)))
        keptDrawing = paper.unfinished()
    }

    override fun begin(x: Float, y: Float) = paper.begin(x, y)

    override fun point(x: Float, y: Float) = paper.point(x, y)

    override fun finish() = paper.finish()

    override fun undo() = paper.undo()

    override fun clear() = paper.clear()

    override fun openHelp() = paper.setHelpShown(true)

    override fun closeHelp() = paper.setHelpShown(false)

    override fun showExample(isShown: Boolean) = paper.setExampleShown(isShown)

    override fun keepDrawing() = paper.closeSuccess()

    override fun useMyDrawing() {
        if (!state.value.isDemo) showPreview()
    }

    override fun seeInScene() {
        if (state.value.attempt?.isGuessed == true) showPreview()
    }

    private fun showPreview() {
        val place = drawnPlace ?: return
        keepUnfinished()
        // Blank paper cannot fill a place.
        val drawing = paper.unfinished() ?: return
        val outcome = if (drawing.guessedStrokes == null) PlacementOutcome.Chosen else PlacementOutcome.Guessed
        paper.setHelpShown(false)
        paper.closeSuccess()
        paper.hide()
        val placed =
            PlacedDrawing(
                promptId = drawing.promptId,
                strokes = drawing.strokes,
                outcome = outcome,
                stars = drawing.stars,
            )
        show(CampaignScreen.Preview(place.id), CampaignPreview(place, placed))
        save()
    }

    override fun placeDrawing() {
        if (isReady && state.value.save == CampaignSave.Idle) savePreview()
    }

    private fun savePreview() {
        val preview = state.value.preview ?: return
        mutableState.update { it.copy(save = CampaignSave.Saving) }
        write {
            var before = journal.progress
            val isStored = journal.commit { saved ->
                before = saved.withReachedStops()
                // Another window may have deleted the journey, which closes the later places again.
                val isOpen = before.openPlace(preview.place.id) != null
                if (isOpen) saved.withPlaced(preview.place, preview.drawing) else saved
            }
            finishPlacing(preview, before, isStored)
        }
    }

    private fun finishPlacing(preview: CampaignPreview, before: CampaignProgress, isStored: Boolean) {
        // The player may have left the journey meanwhile. Then the scene shows the picture on the next visit.
        val isPreviewShown = state.value.preview === preview
        val save = if (isStored || !isPreviewShown) CampaignSave.Idle else CampaignSave.Failed
        mutableState.update { it.copy(save = save) }
        if (!isPreviewShown) {
            mutableState.update { it.copy(progress = journal.progress) }
        } else if (isStored) {
            paper.close()
            showScene(CampaignRoute.stopOf(preview.place).id)
            mutableState.update { it.copy(celebration = celebration(preview.place, before, journal.progress)) }
        }
    }

    override fun drawAgain() {
        val (place, drawing) = state.value.preview ?: return
        if (!isReady || state.value.engine == CampaignEngine.Unavailable) return
        journal.update { it.withoutDraft(place, drawing.strokes) }
        // Blank, even if another window has begun a newer drawing here. That one stays until something new is drawn.
        openPaper(place, drawing = null)
        save()
    }

    override fun startNewDay() {
        val stop = (state.value.screen as? CampaignScreen.Scene)?.let { CampaignRoute.stop(it.stopId) } ?: return
        if (!isReady || !journal.progress.isNight(stop)) return
        journal.update { it.withNewDay(stop) }
        mutableState.update { it.copy(progress = journal.progress) }
        save()
    }

    override fun back(): Boolean {
        val screen = state.value.screen
        if (isReady) {
            when (screen) {
                CampaignScreen.Map -> Unit
                CampaignScreen.Passport,
                is CampaignScreen.Scene -> moveTo(CampaignScreen.Map)
                is CampaignScreen.Drawing -> drawnPlace?.let(::returnToScene)
                is CampaignScreen.Preview -> returnToPaper(screen)
            }
        }
        return screen != CampaignScreen.Map
    }

    private fun returnToScene(place: CampaignPlace) = moveTo(CampaignScreen.Scene(CampaignRoute.stopOf(place).id))

    private fun returnToPaper(preview: CampaignScreen.Preview) {
        show(CampaignScreen.Drawing(preview.placeId))
        paper.show()
    }

    override fun retrySave() {
        if (state.value.save != CampaignSave.Failed) return
        if (state.value.preview == null) eraseJourney() else savePreview()
    }

    override fun cancelSave() {
        if (state.value.save == CampaignSave.Failed) mutableState.update { it.copy(save = CampaignSave.Idle) }
    }

    override fun retryEngine() {
        if (state.value.engine != CampaignEngine.Ready) requireEngine()
    }

    override fun closeCelebration() = mutableState.update { it.copy(celebration = null) }

    override fun clearJourney() {
        if (!isReady) return
        moveTo(CampaignScreen.Map)
        eraseJourney()
    }

    private fun eraseJourney() {
        mutableState.update { it.copy(save = CampaignSave.Saving) }
        write {
            val isErased = journal.clear()
            val save = if (isErased) CampaignSave.Idle else CampaignSave.Failed
            mutableState.update {
                it.copy(progress = journal.progress, hasOldFiles = journal.hasOldFiles, save = save)
            }
        }
    }
}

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
