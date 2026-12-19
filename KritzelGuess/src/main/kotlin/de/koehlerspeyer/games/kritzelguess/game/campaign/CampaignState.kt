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
 * score and no deadline. Once the robot has guessed the drawing, the paper stays open and the robot stays quiet.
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
) {
    val isGuessed
        get() = guessedStrokes != null

    /** The player may draw, also after the robot's correct guess. */
    val isPaperOpen
        get() = round.isDrawingEnabled || isGuessed && !round.isPaused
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

/** A stage that the last accepted drawing completed. [opened] is the stop it opened, if any. */
internal data class CampaignCelebration(
    val stop: CampaignStop,
    val stage: CampaignStage,
    val opened: CampaignStop? = null,
)

internal data class CampaignUiState(
    /** False until the saved journey has been read. */
    val isLoaded: Boolean = false,
    val progress: CampaignProgress = CampaignProgress(),
    val screen: CampaignScreen = CampaignScreen.Map,
    val attempt: CampaignAttempt? = null,
    val preview: CampaignPreview? = null,
    val celebration: CampaignCelebration? = null,
    val engine: CampaignEngine = CampaignEngine.Loading,
    val save: CampaignSave = CampaignSave.Idle,
)

/** What the player can do in the journey. Each call does nothing when it does not fit the current screen. */
@Suppress("TooManyFunctions") // One explicit list of the journey's buttons and gestures.
internal interface CampaignActions {
    fun openMap()

    fun openPassport()

    fun openStop(stopId: String)

    /** Opens the paper for a place and continues its unfinished drawing, if there is one. */
    fun draw(placeId: String)

    fun begin(x: Float, y: Float)

    fun point(x: Float, y: Float)

    fun finish()

    fun undo()

    fun clear()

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

    /** Saves the previewed drawing and everything it unlocks together, then returns to the scene. */
    fun placeDrawing()

    /** Starts a new attempt on blank paper. The placed picture stays until a new one is accepted. */
    fun drawAgain()

    /** Goes one screen back and keeps an unfinished drawing. Returns false on the map, where Home follows. */
    fun back(): Boolean

    fun retrySave()

    fun cancelSave()

    fun retryEngine()

    fun closeCelebration()

    /** Deletes the journey's pictures and progress and nothing else. The screen asks first. */
    fun clearJourney()
}
