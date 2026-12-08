/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.game.multiplayer

import de.koehlerspeyer.games.kritzelguess.game.GameFormat
import de.koehlerspeyer.games.kritzelguess.ml.DrawingDifficulty

/** Host-owned explicit match, pause and recovery transitions, serialized by the session owner. */
@Suppress("TooManyFunctions") // One authoritative reducer exposes the distinct match/clock/recovery events.
internal class MultiplayerMatchEngine(
    matchId: String,
    settings: MultiplayerSettings,
    players: List<MultiplayerMatchPlayer>,
    hostEpoch: Long = 0,
    private val hostPlayerId: String = players.firstOrNull()?.id.orEmpty(),
) {
    var state = MultiplayerMatchState(matchId = matchId, settings = settings, players = players, hostEpoch = hostEpoch)
        private set

    private val deliveryGraceMs = MultiplayerLimits.MAX_COLLECTION_GRACE_MS
    private var currentNowMs = 0L

    init {
        require(matchId.isNotBlank() && matchId.length <= MultiplayerLimits.MAX_IDENTIFIER_LENGTH)
        require(players.size in MultiplayerLimits.MIN_ACTIVE_PLAYERS..MultiplayerLimits.MAX_PLAYERS)
        require(players.map { it.id }.distinct().size == players.size)
        require(
            players.all { player ->
                player.id.isNotBlank() &&
                    player.id.length <= MultiplayerLimits.MAX_IDENTIFIER_LENGTH &&
                    player.name.isNotBlank() &&
                    player.name.length <= MultiplayerLimits.MAX_NAME_LENGTH
            },
        )
        require(players.any { it.id == hostPlayerId })
    }

    fun prepareRound(
        targetId: String,
        difficulty: DrawingDifficulty,
        nowMs: Long = currentNowMs,
    ): MultiplayerMatchState {
        require(targetId.isNotBlank() && targetId.length <= MultiplayerLimits.MAX_IDENTIFIER_LENGTH)
        check(!state.isMatchFinished && !state.isPaused)
        check(state.phase in setOf(MultiplayerMatchPhase.PREPARING, MultiplayerMatchPhase.REVEAL))
        check(state.activePlayers.isNotEmpty())
        currentNowMs = nowMs
        val number = state.round?.let { it.number + if (it.isFinalized) 1 else 0 } ?: 1
        val deadline = state.preparationDeadlineAtMs ?: nowMs + MultiplayerLimits.PHASE_WAIT_MS
        return update(
            state.copy(
                phase = MultiplayerMatchPhase.PREPARING,
                round =
                    MultiplayerRound(
                        number = number,
                        targetId = targetId,
                        difficulty = difficulty,
                        durationMs = state.settings.durationFor(difficulty),
                        participantIds = state.activePlayers.map { it.id },
                    ),
                accumulatedPauseMs = 0,
                phaseDeadlineAtMs = deadline,
                preparationDeadlineAtMs = deadline,
            ),
        )
    }

    fun scheduleRound(startAtMs: Long): MultiplayerMatchState {
        require(startAtMs in 0..Long.MAX_VALUE - MultiplayerLimits.MAX_ROUND_SPAN_MS)
        val round = checkNotNull(state.round)
        check(state.phase == MultiplayerMatchPhase.PREPARING && round.startsAtMs == null && !state.isPaused)
        return update(
            state.copy(
                phase = MultiplayerMatchPhase.COUNTDOWN,
                round = round.copy(startsAtMs = startAtMs),
                accumulatedPauseMs = 0,
                phaseDeadlineAtMs = startAtMs + round.durationMs,
            ),
        )
    }

    fun tick(nowMs: Long): MultiplayerMatchState {
        currentNowMs = nowMs
        val round =
            state.round?.takeIf { candidate ->
                candidate.startsAtMs != null && !candidate.isFinalized && !state.isPaused && !state.isMatchFinished
            } ?: return state
        val elapsed = state.activeElapsedMs(nowMs)
        return when {
            elapsed >= round.durationMs + deliveryGraceMs -> finalizeRound()
            elapsed >= round.durationMs && state.phase != MultiplayerMatchPhase.COLLECTING ->
                update(state.copy(phase = MultiplayerMatchPhase.COLLECTING))
            nowMs >= checkNotNull(round.startsAtMs) + state.accumulatedPauseMs &&
                state.phase == MultiplayerMatchPhase.COUNTDOWN ->
                update(state.copy(phase = MultiplayerMatchPhase.DRAWING, preparationDeadlineAtMs = null))
            else -> state
        }
    }

    fun recordResult(playerId: String, outcome: MultiplayerOutcome, elapsedMs: Long, receivedAtMs: Long): Boolean {
        currentNowMs = receivedAtMs
        val round = state.round
        val report = MultiplayerRoundResult(playerId = playerId, outcome = outcome, elapsedMs = elapsedMs)
        if (
            round == null ||
                !state.acceptsResult(
                    round = round,
                    report = report,
                    receivedAtMs = receivedAtMs,
                    graceMs = deliveryGraceMs,
                )
        ) {
            return false
        }
        val points =
            if (outcome == MultiplayerOutcome.RECOGNIZED) {
                state.settings.format.scoreAt(
                    basePoints = round.difficulty.maximumScore,
                    standardMs = round.difficulty.defaultRoundDurationMs,
                    roundMs = round.durationMs,
                    elapsedMs = elapsedMs,
                )
            } else {
                0
            }
        val phase =
            when {
                state.isPaused -> state.phase
                state.activeElapsedMs(receivedAtMs) >= round.durationMs -> MultiplayerMatchPhase.COLLECTING
                else -> MultiplayerMatchPhase.DRAWING
            }
        update(state.copy(phase = phase, round = round.copy(results = round.results + report.copy(points = points))))
        if (!state.isPaused && state.allRemainingRecognized()) {
            finalizeRound()
        }
        return true
    }

    fun setConnected(playerId: String, isConnected: Boolean): MultiplayerMatchState =
        update(
            state.copy(
                players =
                    state.players.map { player ->
                        if (player.id == playerId) player.copy(isConnected = isConnected) else player
                    },
            ),
        )

    /** Expired/voluntary departures leave the current quorum; surviving players continue automatically. */
    fun forfeit(playerId: String): MultiplayerMatchState {
        val isAccepting =
            !state.isMatchFinished &&
                state.phase !in setOf(MultiplayerMatchPhase.COMPLETE, MultiplayerMatchPhase.INTERRUPTED)
        val isPresent = state.players.any { it.id == playerId && !it.isForfeited }
        if (!isAccepting || !isPresent) return state
        val remainingRound =
            state.round?.let { round ->
                if (round.isFinalized) {
                    round
                } else {
                    round.copy(
                        participantIds = round.participantIds.filterNot { it == playerId },
                        results = round.results.filterNot { it.playerId == playerId },
                    )
                }
            }
        update(
            state.copy(
                players =
                    state.players.map { player ->
                        if (player.id == playerId) player.copy(isForfeited = true, isConnected = false) else player
                    },
                round = remainingRound,
            ),
        )
        val remaining = state.activePlayers.size
        when {
            remaining == 0 ->
                update(
                    state.copy(
                        phase = MultiplayerMatchPhase.INTERRUPTED,
                        isMatchFinished = true,
                        pausedAtMs = null,
                        round = null,
                    ),
                )
            isSurvivalEndedByForfeit(playerId = playerId, remaining = remaining) ->
                update(state.copy(phase = MultiplayerMatchPhase.COMPLETE, isMatchFinished = true, pausedAtMs = null))
            !state.isPaused && state.round?.isFinalized == false && state.allRemainingRecognized() -> finalizeRound()
        }
        return state
    }

    private fun isSurvivalEndedByForfeit(playerId: String, remaining: Int): Boolean =
        state.settings.format == GameFormat.ALL_YOU_CAN_DRAW && (remaining == 1 || playerId == hostPlayerId)

    fun pause(nowMs: Long): MultiplayerMatchState {
        currentNowMs = nowMs
        if (!state.isPaused && !state.isMatchFinished) {
            update(state.copy(pausedAtMs = nowMs))
        }
        return state
    }

    fun resume(nowMs: Long): MultiplayerMatchState {
        currentNowMs = nowMs
        val pausedAt = state.pausedAtMs ?: return state
        val duration = (nowMs - pausedAt).coerceAtLeast(0)
        update(
            state.copy(
                pausedAtMs = null,
                accumulatedPauseMs = state.accumulatedPauseMs + duration,
                phaseDeadlineAtMs = state.phaseDeadlineAtMs?.plus(duration),
                preparationDeadlineAtMs = state.preparationDeadlineAtMs?.plus(duration),
            ),
        )
        if (state.round?.isFinalized == false && state.allRemainingRecognized()) {
            finalizeRound()
        }
        return state
    }

    fun renewPreparationDeadline(nowMs: Long): MultiplayerMatchState =
        update(
            state.copy(
                preparationDeadlineAtMs = nowMs + MultiplayerLimits.PHASE_WAIT_MS,
                phaseDeadlineAtMs = nowMs + MultiplayerLimits.PHASE_WAIT_MS,
            ),
        )

    fun showMatchResults(): MultiplayerMatchState {
        if (!state.isMatchFinished || state.phase != MultiplayerMatchPhase.REVEAL) return state
        return update(state.copy(phase = MultiplayerMatchPhase.COMPLETE))
    }

    fun cancelRound(): MultiplayerMatchState {
        check(!state.isMatchFinished && state.round?.isFinalized != true)
        return update(
            state.copy(
                phase = MultiplayerMatchPhase.PREPARING,
                round = state.round?.copy(startsAtMs = null, results = emptyList()),
                pausedAtMs = null,
                accumulatedPauseMs = 0,
                phaseDeadlineAtMs = state.preparationDeadlineAtMs ?: currentNowMs + MultiplayerLimits.PHASE_WAIT_MS,
            ),
        )
    }

    private fun finalizeRound(): MultiplayerMatchState {
        val round = checkNotNull(state.round)
        val finalizedRound = round.completed(state.players)
        val players = state.players.map { it.credited(finalizedRound, state.settings.format) }
        val isFinished =
            if (state.settings.format == GameFormat.ALL_YOU_CAN_DRAW) {
                val isHostEliminated = players.any { it.id == hostPlayerId && it.eliminatedRound != null }
                isHostEliminated || players.count { !it.isForfeited && it.eliminatedRound == null } <= 1
            } else {
                round.number >= state.settings.rounds
            }
        return update(
            state.copy(
                players = players,
                round = finalizedRound,
                phase = MultiplayerMatchPhase.REVEAL,
                history = (state.history + finalizedRound).takeLast(MultiplayerLimits.MAX_DETAILED_ROUNDS),
                isMatchFinished = isFinished,
                preparationDeadlineAtMs = null,
                phaseDeadlineAtMs = (state.pausedAtMs ?: currentNowMs) + MultiplayerLimits.REVEAL_PLAYBACK_MS,
            ),
        )
    }

    private fun update(updated: MultiplayerMatchState): MultiplayerMatchState {
        if (updated != state) {
            state = updated.copy(revision = state.revision + 1)
        }
        return state
    }

    companion object {
        /** Retains committed scores and the current attempt; the virtual session clock keeps its original domain. */
        fun restore(checkpoint: MultiplayerMatchState, nowMs: Long, hostEpoch: Long): MultiplayerMatchEngine {
            val engine =
                MultiplayerMatchEngine(
                    matchId = checkpoint.matchId,
                    settings = checkpoint.settings,
                    players = checkpoint.players,
                )
            engine.currentNowMs = nowMs
            engine.state =
                checkpoint.copy(
                    revision = checkpoint.revision + 1,
                    hostEpoch = hostEpoch,
                    pausedAtMs = if (checkpoint.isMatchFinished) null else checkpoint.pausedAtMs ?: nowMs,
                )
            return engine
        }
    }
}
