/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.game.multiplayer

internal fun MultiplayerMatchState.acceptsResult(
    round: MultiplayerRound,
    report: MultiplayerRoundResult,
    receivedAtMs: Long,
    graceMs: Long,
): Boolean {
    val isReportable =
        report.outcome in
            setOf(MultiplayerOutcome.RECOGNIZED, MultiplayerOutcome.TIMED_OUT, MultiplayerOutcome.WRITING_DETECTED)
    return isReportable &&
        acceptsReporter(round, report.playerId) &&
        isTimely(round = round, report = report, receivedAtMs = receivedAtMs, graceMs = graceMs)
}

private fun MultiplayerMatchState.acceptsReporter(round: MultiplayerRound, playerId: String): Boolean {
    val isReceiving = !round.isFinalized && phase != MultiplayerMatchPhase.INTERRUPTED
    val isMember = playerId in round.participantIds && players.any { it.id == playerId && !it.isForfeited }
    val isUnreported = round.results.none { it.playerId == playerId }
    return isReceiving && isMember && isUnreported
}

private fun MultiplayerMatchState.isTimely(
    round: MultiplayerRound,
    report: MultiplayerRoundResult,
    receivedAtMs: Long,
    graceMs: Long,
): Boolean {
    val start = round.startsAtMs ?: return false
    val elapsed = activeElapsedMs(receivedAtMs)
    val isDeliverable = receivedAtMs >= start && elapsed < round.durationMs + graceMs
    val isBounded =
        report.elapsedMs in 0..round.durationMs && report.elapsedMs <= elapsed + MULTIPLAYER_MAX_CLOCK_UNCERTAINTY_MS
    val isRecognitionValid =
        report.outcome != MultiplayerOutcome.RECOGNIZED ||
            report.elapsedMs in round.difficulty.defaultFirstGuessDelayMs until round.durationMs
    return isDeliverable && isBounded && isRecognitionValid
}

internal fun MultiplayerMatchState.allRemainingRecognized(): Boolean {
    val current = round ?: return false
    val remaining = current.participantIds.filter { id -> players.any { it.id == id && !it.isForfeited } }
    return remaining.isNotEmpty() &&
        remaining.all { id -> current.results.any { it.playerId == id && it.outcome == MultiplayerOutcome.RECOGNIZED } }
}
