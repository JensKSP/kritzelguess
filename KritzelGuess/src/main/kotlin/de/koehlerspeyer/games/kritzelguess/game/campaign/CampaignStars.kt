/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.game.campaign

import de.koehlerspeyer.games.kritzelguess.game.JourneyTally
import de.koehlerspeyer.games.kritzelguess.ml.DrawingDifficulty

/** The most stars at one place. */
internal val MAX_STARS = DrawingDifficulty.entries.size

internal val CampaignStop.maxStars
    get() = places.size * MAX_STARS

/** The stars at [place]. The hardest drawing that the robot has recognized there counts. */
internal fun CampaignProgress.stars(place: CampaignPlace): Int = placed[place.id]?.stars ?: 0

internal fun CampaignProgress.stars(stop: CampaignStop): Int = stop.places.sumOf { stars(it) }

/** What the journey has earned for the player's hat. */
internal fun CampaignProgress.tally(): JourneyTally {
    val finished = CampaignRoute.stops.filter { isComplete(it) }
    return JourneyTally(
        mostStars = CampaignRoute.stops.flatMap { it.places }.maxOf { stars(it) },
        finishedStops = finished.map { it.id }.toSet(),
        goldenStops = finished.filter { stars(it) == it.maxStars }.map { it.id }.toSet(),
    )
}

/** What the drawing on the paper can still earn at its level. Once the time is over, that is one star. */
internal val CampaignAttempt.worth: Int
    get() = if (isTimeUp) 1 else place.level.stars

/** What the drawing on the paper earns. Without the robot's correct guess that is nothing yet. */
internal val CampaignAttempt.stars: Int
    get() = if (isGuessed) worth else 0

/** The stars of a place as its paper shows them: those in the picture or those of this drawing, if it has more. */
internal fun CampaignProgress.paperStars(attempt: CampaignAttempt): Int =
    maxOf(a = stars(attempt.place), b = attempt.stars)
