/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.game.campaign

import de.koehlerspeyer.games.kritzelguess.drawing.DrawingSnapshot
import de.koehlerspeyer.games.kritzelguess.drawing.Stroke
import de.koehlerspeyer.games.kritzelguess.game.GuessAttempt
import de.koehlerspeyer.games.kritzelguess.ml.DrawingDifficulty

/** How a drawing got into the picture. It never changes what the player sees. */
internal enum class PlacementOutcome {
    /** The robot guessed the drawing. */
    Guessed,

    /** The player chose "Use my drawing". */
    Chosen,
}

/** The player's picture at a place. The [strokes] are saved without their timing. */
internal data class PlacedDrawing(
    val promptId: String,
    val strokes: List<Stroke>,
    val outcome: PlacementOutcome,
    /** What the hardest drawing here has earned that the robot has recognized. It may be an earlier one. */
    val stars: Int = 0,
)

/**
 * A drawing the player left before placing it. [guessedStrokes] is the number of strokes it had when the robot guessed
 * it, or null while it is still unguessed.
 */
internal data class UnfinishedDrawing(
    val promptId: String,
    val strokes: List<Stroke>,
    val guessedStrokes: Int? = null,
    /** What the robot has said about it. It goes on from there instead of repeating itself. */
    val guesses: List<GuessAttempt> = emptyList(),
    /** What the player has used of the time for it. */
    val usedMs: Long = 0,
    /** How many of the last strokes undo can take back, as in [DrawingSnapshot]. */
    val penStrokes: Int = strokes.size,
    /** How hard it was when it began, or null if only its place can tell. The path may change before it is done. */
    val level: DrawingDifficulty? = null,
)

/**
 * Everything the journey saves. Stars and newly opened stops follow from the filled places. Opened stops are saved as
 * well, so a stop that joins the path later never locks one the player has already reached.
 */
internal data class CampaignProgress(
    val routeRevision: Int = CampaignRoute.REVISION,
    val placed: Map<String, PlacedDrawing> = emptyMap(),
    val unfinished: Map<String, UnfinishedDrawing> = emptyMap(),
    val openedStops: Set<String> = setOf(CampaignRoute.stops.first().id),
    val lastStopId: String? = null,
    val lastPlaceId: String? = null,
    /** What the player chose last. The game proposes it at the next place. */
    val level: DrawingDifficulty = DrawingDifficulty.MEDIUM,
)

internal fun CampaignProgress.isOpen(stop: CampaignStop) = stop.id in openedStops

/** Every place has its picture, whoever recognized it. More stars are only a bonus. */
internal fun CampaignProgress.isComplete(stop: CampaignStop) =
    stop.places.isNotEmpty() && stop.places.all { it.id in placed }

internal fun CampaignProgress.picturesIn(stop: CampaignStop) = stop.places.count { it.id in placed }
