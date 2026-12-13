/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.game.multiplayer

import de.koehlerspeyer.games.kritzelguess.game.GameFormat
import de.koehlerspeyer.games.kritzelguess.game.GameMode
import de.koehlerspeyer.games.kritzelguess.game.SharedStart
import de.koehlerspeyer.games.kritzelguess.ml.DrawingDifficulty
import de.koehlerspeyer.games.kritzelguess.multiplayer.PlayerSymbol

internal const val MULTIPLAYER_DELIVERY_GRACE_MS = 2_000L
internal const val MULTIPLAYER_MAX_CLOCK_UNCERTAINTY_MS = 250L

internal data class MultiplayerSettings(
    val format: GameFormat = GameFormat.POINTS_CHALLENGE,
    val mode: GameMode = GameMode.INCREASING,
    val rounds: Int = 3,
    val durationMs: Long = 0,
) {
    init {
        require(rounds in 1..MultiplayerLimits.MAX_ROUNDS)
        require(
            durationMs == 0L ||
                durationMs in MultiplayerLimits.MIN_DURATION_MS..MultiplayerLimits.MAX_DURATION_MS &&
                    durationMs % MultiplayerLimits.TIMER_STEP_MS == 0L,
        )
        require(format != GameFormat.ALL_YOU_CAN_DRAW || mode.fixedModel != null)
    }
}

internal enum class MultiplayerMatchPhase {
    PREPARING,
    COUNTDOWN,
    DRAWING,
    COLLECTING,
    REVEAL,
    COMPLETE,
    INTERRUPTED,
}

internal enum class MultiplayerOutcome {
    RECOGNIZED,
    TIMED_OUT,
    WRITING_DETECTED,
    CONNECTION_LOST,
    FORFEITED,
}

internal data class MultiplayerMatchPlayer(
    val id: String,
    val name: String,
    val isConnected: Boolean = true,
    val totalPoints: Int = 0,
    val completedRounds: Int = 0,
    val eliminatedRound: Int? = null,
    val isForfeited: Boolean = false,
    /** The symbol the player wore in the lobby when the match started. */
    val symbol: PlayerSymbol = PlayerSymbol.HAT,
)

internal data class MultiplayerRoundResult(
    val playerId: String,
    val outcome: MultiplayerOutcome,
    val elapsedMs: Long,
    val points: Int = 0,
)

internal data class MultiplayerRound(
    val number: Int,
    val targetId: String,
    val difficulty: DrawingDifficulty,
    val durationMs: Long,
    val participantIds: List<String>,
    val startsAtMs: Long? = null,
    val results: List<MultiplayerRoundResult> = emptyList(),
    val isFinalized: Boolean = false,
) {
    val recognizedCount: Int
        get() = results.count { it.outcome == MultiplayerOutcome.RECOGNIZED }

    val isExampleShown: Boolean
        get() = isFinalized && recognizedCount == 0

    val replayDurationMs: Long
        get() =
            if (recognizedCount == participantIds.size) {
                results.maxOfOrNull { it.elapsedMs } ?: durationMs
            } else {
                durationMs
            }
}

internal data class MultiplayerMatchState(
    val matchId: String,
    val settings: MultiplayerSettings,
    val players: List<MultiplayerMatchPlayer>,
    val phase: MultiplayerMatchPhase = MultiplayerMatchPhase.PREPARING,
    val round: MultiplayerRound? = null,
    val history: List<MultiplayerRound> = emptyList(),
    val isMatchFinished: Boolean = false,
    val revision: Long = 0,
    val pausedAtMs: Long? = null,
    val accumulatedPauseMs: Long = 0,
    val phaseDeadlineAtMs: Long? = null,
    val hostEpoch: Long = 0,
    val preparationDeadlineAtMs: Long? = null,
) {
    val isPaused: Boolean
        get() = pausedAtMs != null

    val activePlayers: List<MultiplayerMatchPlayer>
        get() = players.filter { !it.isForfeited && it.eliminatedRound == null }

    val standings: List<MultiplayerStanding>
        get() {
            val ordered =
                players.sortedWith(
                    compareBy<MultiplayerMatchPlayer> { it.isForfeited }
                        .thenByDescending {
                            if (settings.format == GameFormat.POINTS_CHALLENGE) it.totalPoints else it.completedRounds
                        },
                )
            var rank = 0
            var lastValue: Int? = null
            return ordered.mapIndexed { index, player ->
                val value =
                    if (settings.format == GameFormat.POINTS_CHALLENGE) player.totalPoints else player.completedRounds
                if (lastValue != value) rank = index + 1
                lastValue = value
                MultiplayerStanding(
                    playerId = player.id,
                    rank = if (player.isForfeited) null else rank,
                    points = player.totalPoints,
                    completedRounds = player.completedRounds,
                )
            }
        }
}

internal data class MultiplayerStanding(val playerId: String, val rank: Int?, val points: Int, val completedRounds: Int)

internal fun MultiplayerSettings.durationFor(difficulty: DrawingDifficulty): Long =
    durationMs.takeIf { it > 0 } ?: difficulty.defaultRoundDurationMs

internal fun MultiplayerMatchState.activeElapsedMs(nowMs: Long): Long {
    val start = round?.startsAtMs ?: return 0
    val end = pausedAtMs ?: nowMs
    return (end - start - accumulatedPauseMs).coerceAtLeast(0)
}

/** The proposal ID stays stable; a newly joining local scheduler uses the resumed wall-clock start. */
internal fun MultiplayerRound.localStartAtMs(accumulatedPauseMs: Long, clockOffsetMs: Long): Long =
    checkNotNull(startsAtMs) + accumulatedPauseMs - clockOffsetMs

/** The shared round's start on this device's clock after the host's pauses; null before the host schedules it. */
internal fun MultiplayerMatchState.localRoundStart(clockOffsetMs: Long): SharedStart? {
    val current = round ?: return null
    return current.startsAtMs?.let {
        SharedStart(
            atMs = current.localStartAtMs(accumulatedPauseMs = accumulatedPauseMs, clockOffsetMs = clockOffsetMs),
            // The host stays in its countdown, paused or not, until its round begins.
            isPending = phase == MultiplayerMatchPhase.COUNTDOWN,
        )
    }
}

/** The shared round's deadline on this device's clock while the match draws; a shared pause stops it. */
internal fun MultiplayerMatchState.localDeadlineAtMs(clockOffsetMs: Long): Long? {
    val current = round ?: return null
    val isRunning =
        phase == MultiplayerMatchPhase.DRAWING && !isPaused && !current.isFinalized && current.startsAtMs != null
    return if (isRunning) {
        current.localStartAtMs(accumulatedPauseMs = accumulatedPauseMs, clockOffsetMs = clockOffsetMs) +
            current.durationMs
    } else {
        null
    }
}
