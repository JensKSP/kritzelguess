/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.game

import de.koehlerspeyer.games.kritzelguess.ml.DrawingDifficulty

/** A picture that the robot has recognized on the journey. [drawnMs] is unknown for one that took several visits. */
internal data class JourneyPicture(val promptId: String, val difficulty: DrawingDifficulty, val drawnMs: Long? = null)

private val JourneyPicture.isLightning: Boolean
    get() = drawnMs != null && difficulty.isLightning(drawnMs)

/** Adds what the picture journey has reached. */
internal fun PlayerStats.record(reached: JourneyTally): PlayerStats {
    val best =
        JourneyTally(
            mostStars = maxOf(a = journey.mostStars, b = reached.mostStars),
            finishedStops = journey.finishedStops + reached.finishedStops,
            goldenStops = journey.goldenStops + reached.goldenStops,
        )
    return copy(journey = best).withEarnedBadges()
}

/** Adds a picture of the journey, which the robot has recognized. */
internal fun PlayerStats.record(picture: JourneyPicture): PlayerStats {
    val key = RoundKey(mode = PlayMode.SOLO, format = null, difficulty = picture.difficulty)
    val tally = rounds[key] ?: RoundTally()
    val drawing = drawings[picture.promptId] ?: DrawingTally(picture.difficulty)
    return copy(
            // Nobody hurries there, so the time is no part of the averages.
            rounds = rounds + (key to tally.copy(rounds = tally.rounds + 1, recognized = tally.recognized + 1)),
            drawings =
                drawings +
                    (picture.promptId to
                        drawing.copy(
                            drawn = drawing.drawn + 1,
                            recognized = drawing.recognized + 1,
                            fastestMs = listOfNotNull(drawing.fastestMs, picture.drawnMs).minOrNull(),
                        )),
            events =
                events
                    .counted(StatsEvent.LIGHTNING, picture.isLightning)
                    .counted(StatsEvent.NEMESIS_DEFEATED, drawing.isNemesis),
        )
        .withEarnedBadges()
}

/** The drawings that the robot has recognized, in a game or on the journey. */
internal val PlayerStats.recognizedIds: Set<String>
    get() = drawings.filterValues { it.recognized > 0 }.keys
