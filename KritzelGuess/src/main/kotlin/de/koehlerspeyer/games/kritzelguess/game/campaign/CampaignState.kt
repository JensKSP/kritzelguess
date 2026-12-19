/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.game.campaign

import de.koehlerspeyer.games.kritzelguess.game.GameState

internal sealed interface CampaignScreen {
    data object Map : CampaignScreen

    data object Passport : CampaignScreen

    data class Scene(val stopId: String) : CampaignScreen

    data class Drawing(val placeId: String) : CampaignScreen

    data class Preview(val placeId: String) : CampaignScreen
}

/**
 * One try at a place. [round] schedules and records the robot's guesses as in an untimed practice round; it carries no
 * score and no deadline. Sunset only costs stars. Once the robot has guessed the drawing, the paper stays open and the
 * robot stays quiet.
 */
internal data class CampaignAttempt(
    val place: CampaignPlace,
    val round: GameState,
    val isPenDown: Boolean = false,
    /** The number of strokes when the robot's correct guess was announced. Undo never goes below it. */
    val guessedStrokes: Int? = null,
    /** The success bubble with "Finish my drawing" and "See it in the meadow" shows. */
    val isSuccessShown: Boolean = false,
    /** The robot has looked at the drawing, has nothing left to guess and the paper has been quiet for a while. */
    val isStuck: Boolean = false,
    /** The choices of a stuck robot show, either because it is stuck or because the player asked for help. */
    val isHelpShown: Boolean = false,
    val isExampleShown: Boolean = false,
    /** How much of the stop's day is gone, in whole seconds, so the screens do not change with every tick. */
    val daylightUsedMs: Long = 0,
    /** The sun has set on this drawing. */
    val isLate: Boolean = false,
    /** The sun has set during this visit to the paper, which is news to the player. */
    val hasSunJustSet: Boolean = false,
    /** What the drawing earned with the robot's correct guess. */
    val stars: Int = 0,
) {
    val isGuessed
        get() = guessedStrokes != null

    /** The player may draw, also after the robot's correct guess. */
    val isPaperOpen
        get() = round.isDrawingEnabled || isGuessed && !round.isPaused

    /** What the drawing has earned, or the most it can still earn if the next guess is correct. */
    val starsInReach
        get() = if (isGuessed) stars else starsFor(isLate, guesses = round.guessHistory.size + 1)
}

internal enum class CampaignEngine {
    Loading,
    Ready,

    /** The real model cannot run, so no new drawing can start. Finished pictures stay visible. */
    Unavailable,
}

internal enum class CampaignSave {
    Idle,
    Saving,

    /** The last write failed. The picture on disk is still the previous one. */
    Failed,
}

/** A drawing shown in its place before the player accepts it. */
internal data class CampaignPreview(val place: CampaignPlace, val drawing: PlacedDrawing)

/**
 * What the last accepted drawing achieved. [stage] is the one it completed and [opened] the stop that its stars opened,
 * if any.
 */
internal data class CampaignCelebration(
    val stop: CampaignStop,
    val stage: CampaignStage?,
    val opened: CampaignStop? = null,
)

internal data class CampaignUiState(
    /** False until the saved journey has been read. */
    val isLoaded: Boolean = false,
    /** Reading it failed and is tried again. The journey may still be intact, so nothing replaces it. */
    val isUnreadable: Boolean = false,
    /** Files of an earlier journey that this version cannot read are still there. The player can delete them. */
    val hasOldFiles: Boolean = false,
    val progress: CampaignProgress = CampaignProgress(),
    val screen: CampaignScreen = CampaignScreen.Map,
    val attempt: CampaignAttempt? = null,
    val preview: CampaignPreview? = null,
    val celebration: CampaignCelebration? = null,
    val engine: CampaignEngine = CampaignEngine.Loading,
    /** A demo engine stands in for the real one in some developer builds. It earns nothing. */
    val isDemo: Boolean = false,
    val save: CampaignSave = CampaignSave.Idle,
)

/** Without the robot no new drawing starts, but one that was begun stays within reach. */
internal fun CampaignUiState.canDraw(placeId: String) = engine == CampaignEngine.Ready || placeId in progress.unfinished

internal val CampaignUiState.isClearable
    get() = progress.isStarted || hasOldFiles

/** A finished drawing can always be looked at. */
internal fun CampaignUiState.canOpen(placeId: String) = placeId in progress.placed || canDraw(placeId)

/** Where the player can go. */
internal interface CampaignNavigation {
    fun openMap()

    fun openPassport()

    fun openStop(stopId: String)

    /** Opens the paper for a place and continues its unfinished drawing, if there is one. */
    fun draw(placeId: String)

    /** Goes one screen back and keeps an unfinished drawing. Returns false on the map, where Home follows. */
    fun back(): Boolean

    fun closeCelebration()
}

/** What the player can do on the paper. */
internal interface CampaignPaperActions {
    fun begin(x: Float, y: Float)

    fun point(x: Float, y: Float)

    fun finish()

    fun undo()

    fun clear()
}

/** The answers to the robot while a drawing is on the paper. */
internal interface CampaignRobotActions {
    /** Shows the choices of a stuck robot at any time. */
    fun openHelp()

    /** "Keep drawing": closes the choices. A new stroke does the same. */
    fun closeHelp()

    fun showExample(isShown: Boolean)

    /** Takes the drawing to the preview although the robot did not guess it. Needs ink. */
    fun useMyDrawing()

    /** "Finish my drawing": closes the success bubble and leaves the paper open. */
    fun keepDrawing()

    /** "See it in the meadow": takes a guessed drawing to the preview. */
    fun seeInScene()

    fun retryEngine()
}

/** What happens to finished pictures. */
internal interface CampaignPictureActions {
    /** Saves the previewed drawing and everything it unlocks together, then returns to the scene. */
    fun placeDrawing()

    /** Starts a new attempt on blank paper. The placed picture stays until a new one is accepted. */
    fun drawAgain()

    /** Lets the sun rise again at the stop that shows. Works only once it has set. */
    fun startNewDay()

    fun retrySave()

    fun cancelSave()

    /** Deletes the journey's pictures and progress and nothing else. The screen asks first. */
    fun clearJourney()
}

/** What the player can do in the journey. Each call does nothing when it does not fit the current screen. */
internal interface CampaignActions :
    CampaignNavigation, CampaignPaperActions, CampaignRobotActions, CampaignPictureActions
