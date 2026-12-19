/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.game.campaign

import de.koehlerspeyer.games.kritzelguess.drawing.DrawingSnapshot
import de.koehlerspeyer.games.kritzelguess.drawing.Stroke

/** Longer drawings lose some points between the others when they are saved, which nobody can see. */
internal const val MAX_FULL_DETAIL_POINTS = 100_000

/** The stop if its scene exists and the player has reached it. */
internal fun CampaignProgress.openStop(stopId: String): CampaignStop? =
    CampaignRoute.stop(stopId)?.takeIf { it.isPlayable && isOpen(it) }

/**
 * Where the player goes on, or null before the first visit. If this version cannot open the last stop, for example
 * after a change of the route, the furthest one that it can open takes its place.
 */
internal fun CampaignProgress.lastOpenStop(): CampaignStop? = lastStopId?.let { last ->
    openStop(last) ?: CampaignRoute.stops.lastOrNull { openStop(it.id) != null }
}

/** The place if the player may draw there. Filled places stay open for a better drawing. */
internal fun CampaignProgress.openPlace(placeId: String): CampaignPlace? {
    val place = CampaignRoute.place(placeId) ?: return null
    val stop = CampaignRoute.stopOf(place)
    return place.takeIf { isOpen(stop) && it.stage in openStages(stop) }
}

/** Fills the place, drops its unfinished drawing and opens the next stop if this finished the first stage. */
internal fun CampaignProgress.withPlaced(
    place: CampaignPlace,
    drawing: PlacedDrawing,
    stops: List<CampaignStop> = CampaignRoute.stops,
): CampaignProgress =
    copy(
            placed = placed + (place.id to drawing),
            unfinished = unfinished - place.id,
            lastStopId = stops.first { place in it.places }.id,
            lastPlaceId = place.id,
        )
        .withReachedStops(stops)

/** Keeps the place's unfinished drawing. Null, for blank paper, removes it. */
internal fun CampaignProgress.withUnfinished(place: CampaignPlace, drawing: UnfinishedDrawing?): CampaignProgress =
    copy(
        unfinished = if (drawing == null) unfinished - place.id else unfinished + (place.id to drawing),
        lastStopId = CampaignRoute.stopOf(place).id,
        lastPlaceId = place.id,
    )

/**
 * Opens the stop after each one whose first stage is complete. Stops opened before stay open, so a saved journey can
 * also gain a stop that joined the path in an update.
 */
internal fun CampaignProgress.withReachedStops(stops: List<CampaignStop> = CampaignRoute.stops): CampaignProgress {
    val reached = stops.zipWithNext().filter { (stop, _) -> isComplete(stop, CampaignStage.Discover) }
    return copy(openedStops = openedStops + stops.first().id + reached.map { (_, next) -> next.id })
}

/** What to celebrate at [place] between two states of the journey. A redrawn place finishes no stage again. */
internal fun celebration(
    place: CampaignPlace,
    before: CampaignProgress,
    after: CampaignProgress,
    stops: List<CampaignStop> = CampaignRoute.stops,
): CampaignCelebration? {
    val stop = stops.first { place in it.places }
    if (before.isComplete(stop, place.stage) || !after.isComplete(stop, place.stage)) return null
    return CampaignCelebration(stop, place.stage, opened = stops.find { after.isOpen(it) && !before.isOpen(it) })
}

/** The strokes as the journey saves them, without their timing and within the size the file allows. */
internal fun DrawingSnapshot.strokesToKeep(): List<Stroke> {
    val step = strokes.sumOf { it.points.size } / MAX_FULL_DETAIL_POINTS + 1
    return strokes.map { stroke ->
        val last = stroke.points.lastIndex
        stroke.copy(
            points =
                stroke.points
                    .filterIndexed { index, _ -> index % step == 0 || index == last }
                    .map { it.copy(timestampMs = 0) },
        )
    }
}
