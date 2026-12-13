/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui

import de.koehlerspeyer.games.kritzelguess.game.AppRoute
import de.koehlerspeyer.games.kritzelguess.game.GamePhase
import de.koehlerspeyer.games.kritzelguess.game.GameState
import de.koehlerspeyer.games.kritzelguess.game.multiplayer.MultiplayerMatchState
import de.koehlerspeyer.games.kritzelguess.game.multiplayer.localDeadlineAtMs

/** The gameplay loop plays faster for the last this many milliseconds of its round. */
internal const val MUSIC_RUSH_MS = 10_000L

/** The gameplay loop's tempo near the deadline. Its pitch stays, so the music sounds hurried rather than squeaky. */
internal const val MUSIC_RUSH_SPEED = 1.12f

/** A tick sounds at every whole second from this many seconds left. */
internal const val TICK_SECONDS = 5

/** The last ticks, from this many seconds left, sound a little higher. */
internal const val HIGH_TICK_SECONDS = 3

/**
 * A tick that a busy main thread delays by up to this much still sounds. One missed by more, as in the background, does
 * not.
 */
internal const val TICK_LATE_MS = 250L

/** One countdown tick, due [secondsLeft] whole seconds before its deadline at [atMs]. */
internal data class CountdownTick(val secondsLeft: Int, val atMs: Long) {
    val isHigh: Boolean
        get() = secondsLeft <= HIGH_TICK_SECONDS
}

/**
 * The deadlines that the countdown follows, as times on this device's `SystemClock.elapsedRealtime()`, or null while
 * that clock stands still or no round runs.
 */
internal data class RoundDeadlines(
    /** The end of this player's own drawing time. Ticks, their haptics and the timer's pulse follow it. */
    val drawing: Long?,
    /** The end of the round that the gameplay loop plays for. The loop's tempo follows it. */
    val loop: Long?,
)

/**
 * Ticks follow this device's own drawing clock, so they always agree with the timer the player sees and with the end of
 * their drawing. In a nearby round that clock starts at the host's shared start and takes on the host's pauses when it
 * resumes, so all devices tick together. A later clock-offset correction does not move it in the middle of a round. A
 * player whose own drawing has finished stops ticking. The host's loop plays for the whole room until the shared round
 * ends.
 */
internal fun roundDeadlines(
    state: GameState,
    sharedRound: MultiplayerMatchState?,
    clockOffsetMs: Long,
    isDefeated: Boolean = false,
): RoundDeadlines {
    val own = ownDeadlineMs(state)
    return when {
        isDefeated -> RoundDeadlines(drawing = null, loop = null)
        sharedRound == null -> RoundDeadlines(drawing = own, loop = own)
        else -> RoundDeadlines(drawing = own, loop = sharedDeadlineMs(sharedRound, clockOffsetMs))
    }
}

/** A local round's clock runs from its latest start; the time used before a pause counts against its budget. */
internal fun ownDeadlineMs(state: GameState): Long? {
    val start = state.startedAtMillis ?: return null
    val isRunning =
        state.route == AppRoute.Game &&
            state.phase == GamePhase.Drawing &&
            !state.isPaused &&
            state.error == null &&
            state.roundDurationMs > 0
    return if (isRunning) start + state.roundDurationMs - state.accumulatedMs else null
}

/** The shared round's deadline on this device's clock while the match draws; a shared pause stops it. */
internal fun sharedDeadlineMs(match: MultiplayerMatchState, clockOffsetMs: Long): Long? =
    match.localDeadlineAtMs(clockOffsetMs)

/**
 * The next tick toward [deadlineMs] after the one for [lastSecondsLeft], or null when none is left. A tick already
 * played in this round never repeats, also not after a pause; one missed by more than [TICK_LATE_MS] is skipped.
 */
internal fun nextTick(deadlineMs: Long, nowMs: Long, lastSecondsLeft: Int? = null): CountdownTick? {
    val first = (lastSecondsLeft?.minus(1) ?: TICK_SECONDS).coerceAtMost(TICK_SECONDS)
    return (first downTo 1)
        .asSequence()
        .map { seconds -> CountdownTick(secondsLeft = seconds, atMs = deadlineMs - seconds * MILLIS_PER_SECOND) }
        .firstOrNull { tick -> tick.isDue(nowMs) }
}

/**
 * The first tick toward [deadlineMs] when the countdown starts or starts again. Without a tick saved for the round, as
 * after a restore from the local checkpoint alone, a tick whose time has passed counts as played: nothing tells whether
 * it sounded before the app closed.
 */
internal fun firstTick(deadlineMs: Long, nowMs: Long, lastSecondsLeft: Int?): CountdownTick? =
    if (lastSecondsLeft == null) {
        nextTick(deadlineMs, nowMs + TICK_LATE_MS)
    } else {
        nextTick(deadlineMs, nowMs, lastSecondsLeft)
    }

/** Whether [this] tick may still sound at [nowMs]: a stalled main thread or the background can make it too late. */
internal fun CountdownTick.isDue(nowMs: Long): Boolean = atMs >= nowMs - TICK_LATE_MS

/** How long until the loop speeds up for [deadlineMs]; zero once it should already play faster. */
internal fun rushDelayMs(deadlineMs: Long, nowMs: Long): Long = (deadlineMs - MUSIC_RUSH_MS - nowMs).coerceAtLeast(0)

/**
 * The whole seconds the drawing timer counts down into during the ticks, such as 5 from 5.0 s to just above 4.0 s, or
 * null outside them. The timer shows them in red.
 */
internal fun finalSecondsLeft(state: GameState): Int? {
    val timeLeft = state.roundTimeLeftMs
    val isFinal = state.phase == GamePhase.Drawing && timeLeft in 1..TICK_SECONDS * MILLIS_PER_SECOND
    return if (isFinal) ((timeLeft + MILLIS_PER_SECOND - 1) / MILLIS_PER_SECOND).toInt() else null
}

/**
 * Names the round of [state] for its saved last tick, from identifiers that survive a process restore: the shared match
 * and its round number in nearby play, and otherwise the local session and its number of finished turns. A restored
 * process counts `sessionId` and `roundId` again from the start, so they only name a nearby round that has no shared
 * state yet.
 */
internal fun countdownRoundKey(state: GameState, sharedRound: MultiplayerMatchState?): String {
    val round = sharedRound?.round
    return when {
        sharedRound != null && round != null -> "match/${sharedRound.matchId}/${round.number}"
        state.isNetworkGame -> "network/${state.sessionId}/${state.roundId}"
        else -> "local/${state.localSessionId}/${state.roundResults.size}"
    }
}
