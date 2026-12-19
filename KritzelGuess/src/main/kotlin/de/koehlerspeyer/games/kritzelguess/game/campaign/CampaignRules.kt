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

/** No more strokes fit on one paper, so there is always room for both ends of each. */
internal const val MAX_STROKES = MAX_FULL_DETAIL_POINTS / 2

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

/**
 * Fills the place and drops the unfinished drawing that became its picture. A new drawing never costs a star. A
 * finished stage starts a new day, and enough stars open the next stop.
 */
internal fun CampaignProgress.withPlaced(
    place: CampaignPlace,
    drawing: PlacedDrawing,
    stops: List<CampaignStop> = CampaignRoute.stops,
): CampaignProgress {
    val stop = stops.first { place in it.places }
    val stars = maxOf(a = drawing.stars, b = placed[place.id]?.stars ?: 0)
    val filled =
        copy(
            placed = placed + (place.id to drawing.copy(stars = stars)),
            unfinished = withoutDraft(place, drawing.strokes).unfinished,
            lastStopId = stop.id,
            lastPlaceId = place.id,
        )
    val isStageNew = !isComplete(stop, place.stage) && filled.isComplete(stop, place.stage)
    return (if (isStageNew) filled.withNewDay(stop) else filled).withReachedStops(stops)
}

/** Drops the place's unfinished drawing if it has these [strokes]. A newer one from another window stays. */
internal fun CampaignProgress.withoutDraft(place: CampaignPlace, strokes: List<Stroke>): CampaignProgress =
    if (unfinished[place.id]?.strokes == strokes) copy(unfinished = unfinished - place.id) else this

/** Keeps the place's unfinished drawing. Null, for blank paper, removes it. */
internal fun CampaignProgress.withUnfinished(place: CampaignPlace, drawing: UnfinishedDrawing?): CampaignProgress =
    copy(
        unfinished = if (drawing == null) unfinished - place.id else unfinished + (place.id to drawing),
        lastStopId = CampaignRoute.stopOf(place).id,
        lastPlaceId = place.id,
    )

/**
 * Opens the stop after each one with enough stars. Stops opened before stay open, so a saved journey can also gain a
 * stop that joined the path in an update.
 */
internal fun CampaignProgress.withReachedStops(stops: List<CampaignStop> = CampaignRoute.stops): CampaignProgress {
    val reached = stops.zipWithNext().filter { (stop, _) -> stop.isPlayable && stars(stop) >= stop.starsToTravel }
    return copy(openedStops = openedStops + stops.first().id + reached.map { (_, next) -> next.id })
}

/**
 * What to celebrate at [place] between two states of the journey: a finished stage, an opened stop or both. A redrawn
 * place finishes no stage again.
 */
internal fun celebration(
    place: CampaignPlace,
    before: CampaignProgress,
    after: CampaignProgress,
    stops: List<CampaignStop> = CampaignRoute.stops,
): CampaignCelebration? {
    val stop = stops.first { place in it.places }
    val stage = place.stage.takeIf { !before.isComplete(stop, it) && after.isComplete(stop, it) }
    val opened = stops.find { after.isOpen(it) && !before.isOpen(it) }
    return if (stage == null && opened == null) null else CampaignCelebration(stop, stage, opened)
}

/**
 * The strokes as the journey saves them, without their timing. If there are more points than the file allows, every
 * stroke loses some, but none of its ends. Saved strokes stay as they are when they are saved again.
 */
internal fun DrawingSnapshot.strokesToKeep(): List<Stroke> {
    val longest = strokes.maxOfOrNull { it.points.size } ?: 0
    val step =
        generateSequence(1) { it * 2 }
            .first { step -> step >= longest || strokes.sumOf { it.keptPoints(step).size } <= MAX_FULL_DETAIL_POINTS }
    return strokes.map { stroke ->
        stroke.copy(points = stroke.keptPoints(step).map { stroke.points[it].copy(timestampMs = 0) })
    }
}

// Every step-th point and the last one.
private fun Stroke.keptPoints(step: Int): List<Int> =
    points.indices.filter { index -> index % step == 0 || index == points.lastIndex }
