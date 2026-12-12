/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.game.multiplayer

import android.os.SystemClock
import de.koehlerspeyer.games.kritzelguess.R

/** Successor hosts retain the old host's virtual monotonic domain through their measured offset. */
internal fun MultiplayerViewModel.sessionNowMs(): Long = SystemClock.elapsedRealtime() + state.value.clockOffsetMs

internal fun MultiplayerViewModel.hostTick(now: Long) {
    val current = engine
    val round = current?.run { state.round }
    if (current != null && round != null && canTickHost(current.state)) {
        val match = current.state
        val isPreparing = match.phase in setOf(MultiplayerMatchPhase.PREPARING, MultiplayerMatchPhase.COUNTDOWN)
        val hasExpired = match.preparationDeadlineAtMs?.let { now >= it } == true
        if (isPreparing && hasExpired) {
            expirePreparation(current)
        } else {
            advanceHostClock(current, round, now)
        }
        maybeAdvance()
    }
}

private fun MultiplayerViewModel.canTickHost(match: MultiplayerMatchState): Boolean {
    val isAuthority = lobby.value.isHost && !lobby.value.isDefeated && !lobby.value.isIsolated
    val hasCompanion = hasSessionCompanion(connectedMemberIds())
    val isRunning = !match.isPaused && !match.isMatchFinished && !recovery.isActive
    return isAuthority && isRunning && hasCompanion
}

private fun MultiplayerViewModel.advanceHostClock(current: MultiplayerMatchEngine, round: MultiplayerRound, now: Long) {
    val match = current.state
    when {
        match.phase == MultiplayerMatchPhase.PREPARING && round.participantIds.all { it in prepared } -> {
            scheduleAcks.clear()
            publish(current.scheduleRound(now + COUNTDOWN_MS))
        }
        match.phase == MultiplayerMatchPhase.COUNTDOWN && isScheduleUnconfirmed(round, now) -> {
            current.cancelRound()
            prepareNextRound()
        }
        else -> {
            val next = current.tick(now)
            if (next.revision != state.value.match?.revision) {
                publish(next)
            }
        }
    }
}

private fun MultiplayerViewModel.isScheduleUnconfirmed(round: MultiplayerRound, now: Long): Boolean {
    val isLate = now >= checkNotNull(round.startsAtMs) - ACK_MARGIN_MS
    return isLate && round.participantIds.any { it !in scheduleAcks }
}

private fun MultiplayerViewModel.expirePreparation(current: MultiplayerMatchEngine) {
    val round = current.state.round ?: return
    val candidates = if (current.state.phase == MultiplayerMatchPhase.COUNTDOWN) scheduleAcks else prepared
    val missing = round.participantIds.filter { it !in candidates }
    val removedPeers = missing.filterNot { it == lobby.value.selfId }
    val remainingMembers = connectedMemberIds() - removedPeers.toSet()
    if (!hasSessionCompanion(remainingMembers)) {
        removedPeers.forEach(session::kick)
        publish(current.pause(sessionNowMs()))
        game.pauseNetworkRound()
        return
    }
    missing.forEach { id ->
        current.forfeit(id)
        if (id == lobby.value.selfId) {
            game.leaveNetworkRound()
        } else {
            session.kick(id)
        }
    }
    mutableState.value = state.value.copy(isPreparationTimedOut = true, notice = R.string.mp_preparation_timeout)
    if (!current.state.isMatchFinished) {
        // Removal ends the expired preparation attempt. The ready survivors receive only a bounded normal countdown.
        current.renewPreparationDeadline(
            sessionNowMs() - MultiplayerLimits.PHASE_WAIT_MS + COUNTDOWN_MS + ACK_MARGIN_MS,
        )
        if (current.state.phase == MultiplayerMatchPhase.PREPARING) {
            scheduleAcks.clear()
            current.scheduleRound(sessionNowMs() + COUNTDOWN_MS)
        } else {
            current.tick(sessionNowMs())
        }
    }
    publish(current.state)
}

internal fun MultiplayerViewModel.synchronizePause() {
    val match = state.value.match ?: return
    if (lobby.value.isDefeated) {
        game.pauseNetworkRound()
        return
    }
    val isPauseRequired = requiresConnectionPause(match)
    val current = engine
    if (lobby.value.isHost && current != null) {
        val updated = if (isPauseRequired) current.pause(sessionNowMs()) else current.resume(sessionNowMs())
        if (updated != state.value.match) {
            publish(updated)
        }
    } else {
        applyGuestPause(match, isPauseRequired)
    }
}

internal fun MultiplayerViewModel.requiresConnectionPause(match: MultiplayerMatchState): Boolean =
    requiresMatchConnectionPause(
        match = match,
        connectedIds = connectedMemberIds(),
        coordinatorId = lobby.value.hostId,
        isRecovering = recovery.isActive,
    )

internal fun MultiplayerViewModel.connectedMemberIds(): Set<String> {
    val members = lobby.value.players
    return members.filter { it.isConnected }.map { it.id }.toSet()
}

private fun MultiplayerViewModel.applyGuestPause(match: MultiplayerMatchState, isPauseRequired: Boolean) {
    if (isPauseRequired && !match.isMatchFinished) {
        game.pauseNetworkRound()
        if (!match.isPaused) {
            mutableState.value = state.value.copy(match = match.copy(pausedAtMs = sessionNowMs()))
        }
    } else if (!match.isPaused) {
        game.resumeNetworkRound(sharedDeadlineMs = match.localDeadlineAtMs(state.value.clockOffsetMs))
    }
}

private const val COUNTDOWN_MS = 3_500L
private const val ACK_MARGIN_MS = 500L
