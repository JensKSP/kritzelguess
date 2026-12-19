/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.game.campaign

import de.koehlerspeyer.games.kritzelguess.ml.DrawingDifficulty

/** The most stars one place can earn. */
internal const val MAX_STARS = 3

/** The robot may need this many guesses, the correct one included, for the third star. */
internal const val GUESSES_FOR_ALL_STARS = 5

/** A day lasts as long as an Easy round for each of a stage's three drawings. Only drawing takes time from it. */
internal val DAY_MS = 3 * DrawingDifficulty.EASY.defaultRoundDurationMs

// The second star of each drawing stands for daylight, so this is a first stage that the robot knew before sunset.
private const val STARS_BEFORE_SUNSET = 2

/**
 * What a drawing earns when the robot guesses it: one star for that, a second before sunset and a third if the robot
 * also needed only a few guesses. A drawing the robot never guessed earns none.
 */
internal fun starsFor(isLate: Boolean, guesses: Int) =
    when {
        isLate -> 1
        guesses > GUESSES_FOR_ALL_STARS -> STARS_BEFORE_SUNSET
        else -> MAX_STARS
    }

/** The stars that open the next stop. They may come from any of this stop's places. */
internal val CampaignStop.starsToTravel
    get() = placesIn(CampaignStage.Discover).size * STARS_BEFORE_SUNSET

internal val CampaignStop.maxStars
    get() = places.size * MAX_STARS

internal fun CampaignProgress.stars(stop: CampaignStop) = stop.places.sumOf { placed[it.id]?.stars ?: 0 }

internal fun CampaignProgress.daylightUsedMs(stop: CampaignStop) = daylightUsed[stop.id] ?: 0

internal fun CampaignProgress.isNight(stop: CampaignStop) = daylightUsedMs(stop) >= DAY_MS

/** Moves the sun at [stop] on by [spentMs]. It stays down once it has set. */
internal fun CampaignProgress.withDaylight(stop: CampaignStop, spentMs: Long): CampaignProgress =
    copy(daylightUsed = daylightUsed + (stop.id to (daylightUsedMs(stop) + spentMs).coerceAtMost(DAY_MS)))

/** The sun rises again. Pictures, stars and unfinished drawings stay. */
internal fun CampaignProgress.withNewDay(stop: CampaignStop): CampaignProgress =
    copy(daylightUsed = daylightUsed - stop.id)
