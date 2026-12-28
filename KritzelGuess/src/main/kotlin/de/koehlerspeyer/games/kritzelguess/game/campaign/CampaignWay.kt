/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.game.campaign

/** The stop if this version has it and the player has reached it. */
internal fun CampaignProgress.openStop(stopId: String): CampaignStop? = CampaignRoute.stop(stopId)?.takeIf(::isOpen)

/**
 * The stop of the last visit, or null before the first one. If this version cannot open the last stop, for example
 * after a change of the route, the furthest one that it can open takes its place.
 */
internal fun CampaignProgress.lastOpenStop(): CampaignStop? = lastStopId?.let { last ->
    openStop(last) ?: CampaignRoute.stops.lastOrNull { openStop(it.id) != null }
}

/**
 * Where the journey goes on: at the last stop while a picture is missing there, then at the first open one that misses
 * some. Null before the first visit.
 */
internal fun CampaignProgress.stopToContinue(): CampaignStop? =
    lastOpenStop()?.let { last ->
        last.takeUnless(::isComplete) ?: CampaignRoute.stops.find { isOpen(it) && !isComplete(it) } ?: last
    }
