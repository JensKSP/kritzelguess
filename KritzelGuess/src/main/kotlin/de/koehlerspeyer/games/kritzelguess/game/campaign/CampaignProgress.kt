/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.game.campaign

import de.koehlerspeyer.games.kritzelguess.drawing.Stroke
import de.koehlerspeyer.games.kritzelguess.game.GuessAttempt

/** How a drawing got into the picture. It never changes what the player sees. */
internal enum class PlacementOutcome {
    /** The robot guessed the drawing. */
    Guessed,

    /** The player chose "Use my drawing". */
    Chosen,
}

/**
 * The player's picture at a place. The [strokes] are saved without their timing. The [stars] are the best the player
 * has earned here, also with an earlier drawing.
 */
internal data class PlacedDrawing(
    val promptId: String,
    val strokes: List<Stroke>,
    val outcome: PlacementOutcome,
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
    /** What it earned when the robot guessed it. */
    val stars: Int = 0,
    /** What the robot has said about it. It goes on from there instead of starting over with fresh chances. */
    val guesses: List<GuessAttempt> = emptyList(),
    /** The sun has set on it, so a new day does not bring the lost stars back. */
    val isLate: Boolean = false,
)

/**
 * Everything the journey saves. Finished stages and stamps follow from the filled places, newly opened stops from their
 * stars. Opened stops are saved as well, so a stop that joins the path later never locks one the player has already
 * reached.
 */
internal data class CampaignProgress(
    val routeRevision: Int = CampaignRoute.REVISION,
    val placed: Map<String, PlacedDrawing> = emptyMap(),
    val unfinished: Map<String, UnfinishedDrawing> = emptyMap(),
    val openedStops: Set<String> = setOf(CampaignRoute.stops.first().id),
    val lastStopId: String? = null,
    val lastPlaceId: String? = null,
    /** How much of the current day has been drawn away at each stop, in milliseconds. */
    val daylightUsed: Map<String, Long> = emptyMap(),
) {
    val isStarted
        get() = placed.isNotEmpty() || unfinished.isNotEmpty()
}

internal fun CampaignProgress.isOpen(stop: CampaignStop) = stop.id in openedStops

internal fun CampaignProgress.isComplete(stop: CampaignStop, stage: CampaignStage): Boolean {
    val places = stop.placesIn(stage)
    return places.isNotEmpty() && places.all { it.id in placed }
}

/** The stages whose places show in the picture. Each opens once the one before it is complete. */
internal fun CampaignProgress.openStages(stop: CampaignStop): List<CampaignStage> {
    val finished = CampaignStage.entries.takeWhile { isComplete(stop, it) }.size
    return CampaignStage.entries.take(finished + 1)
}

/** The stop's stamp: 0 without one, then one more detail for every finished stage up to 3. */
internal fun CampaignProgress.stampDetails(stop: CampaignStop) =
    CampaignStage.entries.takeWhile { isComplete(stop, it) }.size
