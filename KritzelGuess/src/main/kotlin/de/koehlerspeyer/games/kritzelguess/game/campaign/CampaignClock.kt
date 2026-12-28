/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.game.campaign

import de.koehlerspeyer.games.kritzelguess.game.RoundTransitions

// The clock of a drawing that is not easy. It runs from the first line until the robot knows the drawing and stops in a
// pause. The round carries the time that is left, so the paper shows the same clock as the games.

/** A drawing on which the player has already spent [usedMs] goes on with the rest of its time. */
internal fun CampaignAttempt.withClock(usedMs: Long): CampaignAttempt {
    val limitMs = place.level.timeLimitMs ?: return this
    val leftMs = (limitMs - usedMs).coerceIn(minimumValue = 0, maximumValue = limitMs)
    return copy(
        round = round.copy(roundDurationMs = limitMs, roundTimeLeftMs = leftMs),
        isTimeUp = leftMs == 0L,
    )
}

/** A line starts the clock, unless it runs already. */
internal fun CampaignAttempt.withRunningClock(now: Long): CampaignAttempt =
    if (isTimed && endsAtMs == null) {
        copy(endsAtMs = RoundTransitions.elapsed(round, now) + round.roundTimeLeftMs)
    } else {
        this
    }

/** What the player has used of the time, as it is saved with an unfinished drawing. */
internal val CampaignAttempt.usedMs: Long
    get() = if (hasClock) round.roundDurationMs - round.roundTimeLeftMs else 0

/** When the time ends on the clock that the round started by, or null while that clock stands still. */
internal val CampaignAttempt.deadlineMs: Long?
    get() {
        val endsAtMs = endsAtMs?.takeIf { isTimed }
        val startedAtMs = round.startedAtMillis
        return if (endsAtMs == null || startedAtMs == null) null else startedAtMs + endsAtMs - round.accumulatedMs
    }

internal fun CampaignTurn.isTimeOver(now: Long): Boolean {
    val endsAtMs = attempt.endsAtMs?.takeIf { attempt.isTimed && isGuessing }
    return endsAtMs != null && RoundTransitions.elapsed(attempt.round, now) >= endsAtMs
}

internal fun CampaignTurn.withTimeLeft(now: Long): CampaignTurn {
    val endsAtMs = attempt.endsAtMs ?: return this
    val leftMs = (endsAtMs - RoundTransitions.elapsed(attempt.round, now)).coerceAtLeast(0)
    return copy(attempt = attempt.copy(round = attempt.round.copy(roundTimeLeftMs = leftMs)))
}

/** The drawing stays. It can go on without a clock, or the player starts over. */
internal fun CampaignTurn.withTimeUp(): CampaignTurn =
    copy(
        attempt =
            attempt.copy(
                round = attempt.round.copy(roundTimeLeftMs = 0),
                endsAtMs = null,
                isTimeUp = true,
                isTimeUpShown = true,
                isChecking = false,
                isStuck = false,
                isHelpShown = false,
                isExampleShown = false,
            ),
    )
