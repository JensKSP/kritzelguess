/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.game.campaign

import de.koehlerspeyer.games.kritzelguess.game.GameState
import de.koehlerspeyer.games.kritzelguess.ml.DrawingDifficulty

internal sealed interface CampaignScreen {
    data object Map : CampaignScreen

    data class Scene(val stopId: String) : CampaignScreen

    data class Drawing(val placeId: String) : CampaignScreen
}

/**
 * One try at a place. [round] schedules and records the robot's guesses as in an untimed practice round; it carries no
 * score. Unless the drawing is easy, it has a clock, which only decides about the stars. Once the robot has guessed the
 * drawing, the paper stays open and the robot stays quiet.
 */
internal data class CampaignAttempt(
    val place: CampaignPlace,
    val round: GameState,
    val isPenDown: Boolean = false,
    /** The number of strokes when the robot's correct guess was announced. Undo never goes below it. */
    val guessedStrokes: Int? = null,
    /** How long the player drew until then, or null if the drawing had begun on an earlier visit. */
    val drawnMs: Long? = null,
    /** The robot celebrates its correct guess, and the drawing can go into the picture. */
    val isSuccessShown: Boolean = false,
    /** The player is done, and the robot takes another look before it offers its choices. */
    val isChecking: Boolean = false,
    /** The robot has looked at the drawing, has nothing left to guess and the paper has been quiet for a while. */
    val isStuck: Boolean = false,
    /** The choices of a stuck robot show. */
    val isHelpShown: Boolean = false,
    val isExampleShown: Boolean = false,
    /** The player still chooses what to draw here. */
    val isChoosing: Boolean = false,
    /** When the time ends, on the clock of the [round]. Null until the first line and once the time is over. */
    val endsAtMs: Long? = null,
    /** When the robot began its last look after the time, on the same clock. Null before and once it has answered. */
    val lastLookAtMs: Long? = null,
    /** The time is over and the robot did not know the drawing. It can still earn one star. */
    val isTimeUp: Boolean = false,
    /** The paper waits until the player has seen that. */
    val isTimeUpShown: Boolean = false,
    /**
     * The drawing that gave way to this blank paper when its time was up. Until the first line, undo brings it back.
     */
    val replaced: UnfinishedDrawing? = null,
) {
    val isGuessed
        get() = guessedStrokes != null

    val hasClock
        get() = place.level.timeLimitMs != null

    /** All the stars of this drawing depend on the clock. */
    val isTimed
        get() = hasClock && !isTimeUp && !isGuessed

    /** The time is over, and the robot looks at the drawing once more before it says so. */
    val isLastLook
        get() = lastLookAtMs != null

    /**
     * An easy drawing may be copied. For any other the example waits until the end: it is known or its time is over.
     */
    val isExampleAllowed
        get() = !isTimed

    /**
     * The player may draw, also after the robot's correct guess. Only while the robot celebrates it, or while it says
     * that the time is over, the paper waits for the player's answer. Whoever is still drawing would sweep the success
     * away unseen with the next line. Nothing more comes onto the paper during the robot's last look either.
     */
    val isPaperOpen: Boolean
        get() {
            val isForGuesses = round.isDrawingEnabled && !isLastLook && !isTimeUpShown
            return isForGuesses || isGuessed && !isSuccessShown && !round.isPaused
        }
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

/** The last accepted drawing finished the picture of [stop]. [opened] is the stop that follows, if it is new. */
internal data class CampaignCelebration(val stop: CampaignStop, val opened: CampaignStop? = null)

internal data class CampaignUiState(
    /** False until the saved journey has been read. */
    val isLoaded: Boolean = false,
    /** Reading it failed and is tried again. The journey may still be intact, so nothing replaces it. */
    val isUnreadable: Boolean = false,
    val progress: CampaignProgress = CampaignProgress(),
    val screen: CampaignScreen = CampaignScreen.Map,
    val attempt: CampaignAttempt? = null,
    /** The place that has just been filled, until the player goes on. */
    val landedPlaceId: String? = null,
    val celebration: CampaignCelebration? = null,
    val engine: CampaignEngine = CampaignEngine.Loading,
    /** A demo engine stands in for the real one in some developer builds. It earns nothing. */
    val isDemo: Boolean = false,
    val save: CampaignSave = CampaignSave.Idle,
)

/** The stop whose picture shows, or null on the map and on the paper. */
internal val CampaignUiState.shownStop: CampaignStop?
    get() = (screen as? CampaignScreen.Scene)?.run { CampaignRoute.stop(stopId) }

/** Without the robot no new drawing starts, but one that was begun stays within reach. */
internal fun CampaignUiState.canDraw(placeId: String) = engine == CampaignEngine.Ready || placeId in progress.unfinished

/** A finished drawing can always be looked at. */
internal fun CampaignUiState.canOpen(placeId: String) = placeId in progress.placed || canDraw(placeId)

/** Where the player can go. */
internal interface CampaignNavigation {
    fun openMap()

    fun openStop(stopId: String)

    /** Opens the paper for a place and continues its unfinished drawing, if there is one. */
    fun draw(placeId: String)

    /**
     * Goes one screen back. A drawing that the robot knows comes into the picture, and any other waits on its paper.
     * Returns false on the map, where Home follows.
     */
    fun back(): Boolean

    fun closeCelebration()
}

/** The choice between an easy drawing and a difficult one. */
internal interface CampaignLevelActions {
    /** Puts down blank paper for a drawing of this [level]. A drawing on the paper stays, unless its time is over. */
    fun chooseLevel(level: DrawingDifficulty)

    /** The choice is made. The game proposes the same level next time. */
    fun startDrawing()
}

/** What the player can do on the paper. */
internal interface CampaignPaperActions {
    fun begin(x: Float, y: Float)

    fun point(x: Float, y: Float)

    fun finish()

    fun undo()

    fun clear()

    /** Switches between the pen and the eraser. */
    fun toggleEraser()
}

/** The answers to the robot while a drawing is on the paper. */
internal interface CampaignRobotActions {
    /** "Done": the robot takes another look. If it still does not know the drawing, it offers its choices. */
    fun finishDrawing()

    /** "Keep drawing": closes the choices. A new stroke does the same. */
    fun closeHelp()

    fun showExample(isShown: Boolean)

    /** Puts the drawing into the picture although the robot did not guess it. Needs ink. */
    fun useMyDrawing()

    /** Leaves the paper open after the correct guess has been celebrated, or after the time is over. */
    fun keepDrawing()

    /** Puts a guessed drawing into the picture. */
    fun placeDrawing()

    fun retryEngine()
}

/** What happens to finished pictures. */
internal interface CampaignPictureActions {
    fun retrySave()

    fun cancelSave()
}

/** What the player can do in the journey. Each call does nothing when it does not fit the current screen. */
internal interface CampaignActions :
    CampaignNavigation, CampaignLevelActions, CampaignPaperActions, CampaignRobotActions, CampaignPictureActions
