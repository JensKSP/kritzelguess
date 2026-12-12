/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.game.multiplayer

import android.os.SystemClock
import de.koehlerspeyer.games.kritzelguess.game.LocalMultiplayerRound

/** Accept authority/version first, then update local inference only when the attempt changes. */
internal fun MultiplayerViewModel.applyMatch(incoming: MultiplayerMatchState) {
    val match = preserveLocalCompletion(incoming)
    if (isStaleSnapshot(match)) return
    mutableState.value = state.value.copy(match = match, settings = match.settings)
    cacheMatch(match)
    val isTerminal = match.phase in setOf(MultiplayerMatchPhase.COMPLETE, MultiplayerMatchPhase.INTERRUPTED)
    if (isTerminal) {
        game.pauseNetworkRound()
    } else {
        match.round?.let { round -> applyRoundSnapshot(match, round) }
        if (match.isPaused || requiresConnectionPause(match)) {
            game.pauseNetworkRound()
        } else {
            game.resumeNetworkRound(sharedDeadlineMs = match.localDeadlineAtMs(state.value.clockOffsetMs))
        }
        acknowledgeSchedule(match)
    }
}

private fun MultiplayerViewModel.preserveLocalCompletion(incoming: MultiplayerMatchState): MultiplayerMatchState {
    val isLocallyComplete = state.value.match?.phase == MultiplayerMatchPhase.COMPLETE
    val isPreserved = isLocallyComplete && incoming.isMatchFinished && incoming.phase == MultiplayerMatchPhase.REVEAL
    return if (isPreserved) {
        incoming.copy(phase = MultiplayerMatchPhase.COMPLETE)
    } else {
        incoming
    }
}

private fun MultiplayerViewModel.isStaleSnapshot(match: MultiplayerMatchState): Boolean {
    val previous = state.value.match ?: return false
    val isOldRevision = previous.hostEpoch == match.hostEpoch && previous.revision > match.revision
    val isOldAuthority = previous.hostEpoch > match.hostEpoch
    return isOldRevision || isOldAuthority
}

private fun MultiplayerViewModel.applyRoundSnapshot(match: MultiplayerMatchState, round: MultiplayerRound) {
    val key = "${match.matchId}:${round.number}:${round.targetId}"
    if (preparedKey != key) {
        preparedKey = key
        reportedReadyKey = ""
        startedKey = ""
        lastReplayVersion = -1
        isLastReplayFinished = false
        lastResult = 0L
        mutableState.value =
            state.value.copy(replays = emptyMap(), ready = emptySet(), isPreparationTimedOut = false, notice = null)
        replayTransfer.reset(key, round.number)
        if (lobby.value.selfId in round.participantIds) {
            game.prepareNetworkRound(
                LocalMultiplayerRound(
                    targetId = round.targetId,
                    difficulty = round.difficulty,
                    durationMs = round.durationMs,
                    number = round.number,
                    totalRounds = match.settings.rounds,
                    format = match.settings.format,
                ),
            )
        }
    }
}

internal fun MultiplayerViewModel.acknowledgeSchedule(match: MultiplayerMatchState) {
    val round =
        match.round?.takeIf {
            match.phase == MultiplayerMatchPhase.COUNTDOWN && !match.isPaused && lobby.value.selfId in it.participantIds
        } ?: return
    val start = round.startsAtMs ?: return
    val key = "$preparedKey:$start"
    val localStart =
        round.localStartAtMs(
            accumulatedPauseMs = match.accumulatedPauseMs,
            clockOffsetMs = state.value.clockOffsetMs,
        )
    if (startedKey != key && game.startNetworkRound(localStartAtMs = localStart)) {
        startedKey = key
    }
    if (startedKey == key) {
        if (lobby.value.isHost) {
            scheduleAcks += lobby.value.selfId
        } else {
            lastScheduleAck = SystemClock.elapsedRealtime()
            session.sendToHost(
                MultiplayerAppWire.encode(
                    MultiplayerPacket(
                        type = MultiplayerPacketType.SCHEDULE_ACK,
                        matchId = match.matchId,
                        round = round.number,
                        value = start,
                    ),
                ),
            )
        }
    }
}
