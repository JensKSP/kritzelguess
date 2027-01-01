/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.game.campaign

import de.koehlerspeyer.games.kritzelguess.game.RoundTransitions

// The clock of a drawing that is not easy. It runs from the first line until the robot knows the drawing and stops in a
// pause. The round carries the time that is left, so the paper shows the same clock as the games. When it has run down,
// the player may finish a line, and the robot takes a last look. Only then is the time up.

/** How long the last line may take after the time. Then the paper lifts the pen. */
internal const val LAST_LINE_MS = 3_000L

/** How long the last look takes at most, if the robot is slow or still has much to say. */
internal const val LAST_LOOK_MS = 5_000L

// What is left of the time of a drawing whose time is over but not up. It tells that in the saved journey.
private const val MOMENT_MS = 1L

/**
 * A drawing on which the player has already spent [usedMs] goes on with the rest of its time. If the player left it
 * before the robot had taken its last look, that look comes first.
 */
internal fun CampaignAttempt.withClock(usedMs: Long): CampaignAttempt {
    val limitMs = place.level.timeLimitMs ?: return this
    val leftMs = (limitMs - usedMs).coerceIn(minimumValue = 0, maximumValue = limitMs)
    return copy(
        round = round.copy(roundDurationMs = limitMs, roundTimeLeftMs = leftMs),
        endsAtMs = round.accumulatedMs.takeIf { leftMs == MOMENT_MS && !isGuessed },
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

/**
 * What the player has used of the time, as it is saved with an unfinished drawing. The whole time means that it is up.
 * Until then a moment of it stays, also during the last look and once that look was a success. So all the stars stay
 * within reach.
 */
internal val CampaignAttempt.usedMs: Long
    get() {
        val leftMs = round.roundTimeLeftMs.coerceAtLeast(if (isTimeUp) 0 else MOMENT_MS)
        return if (hasClock) round.roundDurationMs - leftMs else 0
    }

/** When the time ends on the clock that the round started by, or null while that clock stands still. */
internal val CampaignAttempt.deadlineMs: Long?
    get() {
        val endsAtMs = endsAtMs?.takeIf { isTimed }
        val startedAtMs = round.startedAtMillis
        return if (endsAtMs == null || startedAtMs == null) null else startedAtMs + endsAtMs - round.accumulatedMs
    }

/** The clock has run down, [graceMs] ago or earlier, and the robot has neither announced a success nor given up. */
internal fun CampaignTurn.isTimeOver(now: Long, graceMs: Long = 0): Boolean {
    val endsAtMs = attempt.endsAtMs?.takeIf { attempt.isTimed }
    return endsAtMs != null && RoundTransitions.elapsed(attempt.round, now) >= endsAtMs + graceMs
}

/** The time that is left [now], also between two ticks. A success keeps what was left then. */
internal fun CampaignTurn.withTimeLeft(now: Long): CampaignTurn {
    val endsAtMs = attempt.endsAtMs?.takeIf { attempt.isTimed } ?: return this
    val leftMs = (endsAtMs - RoundTransitions.elapsed(attempt.round, now)).coerceAtLeast(0)
    return copy(attempt = attempt.copy(round = attempt.round.copy(roundTimeLeftMs = leftMs)))
}

/**
 * Once the time is over and the pen is up, the robot looks at the drawing as if the player had said "Done". Whatever it
 * recognizes now was drawn in time.
 */
internal fun CampaignTurn.withLastLook(now: Long): CampaignTurn {
    if (attempt.isPenDown || attempt.isLastLook || !isTimeOver(now)) return this
    val look =
        attempt.copy(
            lastLookAtMs = RoundTransitions.elapsed(attempt.round, now),
            isChecking = true,
            isStuck = false,
            isHelpShown = false,
        )
    return copy(attempt = look)
}

/** Blank paper needs no look. */
internal fun CampaignTurn.isLastLookOver(now: Long): Boolean {
    val startedAtMs = attempt.lastLookAtMs ?: return false
    return strokeCount == 0 || RoundTransitions.elapsed(attempt.round, now) - startedAtMs >= LAST_LOOK_MS
}

/** The drawing stays. It can go on without a clock, or the player starts over. */
internal fun CampaignTurn.withTimeUp(): CampaignTurn =
    copy(
        attempt =
            attempt.copy(
                round = attempt.round.copy(roundTimeLeftMs = 0),
                endsAtMs = null,
                lastLookAtMs = null,
                isTimeUp = true,
                isTimeUpShown = true,
                isChecking = false,
                isStuck = false,
                isHelpShown = false,
                isExampleShown = false,
            ),
    )
