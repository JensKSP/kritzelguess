/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.game.multiplayer

import android.os.SystemClock
import androidx.lifecycle.viewModelScope
import de.koehlerspeyer.games.kritzelguess.drawing.DrawingReplay
import de.koehlerspeyer.games.kritzelguess.drawing.DrawingReplayCodec
import de.koehlerspeyer.games.kritzelguess.drawing.ReplayMemoryBudget
import de.koehlerspeyer.games.kritzelguess.drawing.recordedReplay
import de.koehlerspeyer.games.kritzelguess.game.RoundOutcome
import java.io.IOException
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Resend preparation acknowledgments until the host publishes its committed schedule. */
internal fun MultiplayerViewModel.prepareLocal(match: MultiplayerMatchState) {
    val round = match.round ?: return
    val now = SystemClock.elapsedRealtime()
    if (canReportPrepared(match, round, now)) {
        reportedReadyKey = preparedKey
        lastPreparedReport = now
        if (lobby.value.isHost) {
            prepared += lobby.value.selfId
        } else {
            sendPrepared(match, round)
        }
    }
}

private fun MultiplayerViewModel.canReportPrepared(
    match: MultiplayerMatchState,
    round: MultiplayerRound,
    now: Long,
): Boolean {
    val isParticipating = match.phase == MultiplayerMatchPhase.PREPARING && lobby.value.selfId in round.participantIds
    val isDue = reportedReadyKey != preparedKey || now - lastPreparedReport >= PREPARED_RETRY_MS
    return isParticipating && isDue && localEngineReady()
}

private fun MultiplayerViewModel.localEngineReady(): Boolean {
    val local = game.state.value
    val isEngineReady = !local.isLoading && !local.isDemo && local.error == null
    val isClockReady = lobby.value.isHost || state.value.clockUncertaintyMs <= MULTIPLAYER_MAX_CLOCK_UNCERTAINTY_MS
    return isEngineReady && isClockReady && fingerprint.isCompleted
}

private fun MultiplayerViewModel.sendPrepared(match: MultiplayerMatchState, round: MultiplayerRound) {
    val key = preparedKey
    viewModelScope.launch {
        val ownFingerprint = fingerprint.await()
        if (preparedKey == key) {
            session.sendToHost(
                MultiplayerAppWire.encode(
                    MultiplayerPacket(
                        type = MultiplayerPacketType.PREPARED,
                        matchId = match.matchId,
                        round = round.number,
                        payload = "$ownFingerprint|${round.targetId}".toByteArray(),
                    ),
                ),
            )
        }
    }
}

private data class LocalReport(
    val match: MultiplayerMatchState,
    val round: MultiplayerRound,
    val result: MultiplayerRoundResult,
)

/** The application envelope binds reports to the exact attempt, not merely a reused round number. */
internal fun MultiplayerViewModel.reportLocalResult(now: Long) {
    val pending = pendingLocalReport(now) ?: return
    val report = pending.result
    // Capture once, before a host can finalize the round synchronously. A report alone is not a win.
    if (lastResult == 0L && report.outcome == MultiplayerOutcome.RECOGNIZED) {
        pendingDrawing =
            MatchDrawing(
                matchId = pending.match.matchId,
                playerId = report.playerId,
                number = pending.round.number,
                target = pending.round.targetId,
                snapshot = game.document.snapshot(),
            )
    }
    lastResult = now
    if (lobby.value.isHost) {
        synchronizePause()
        engine?.recordResult(
            playerId = report.playerId,
            outcome = report.outcome,
            elapsedMs = report.elapsedMs,
            receivedAtMs = now,
        )
        engine?.run { publish(state) }
    } else {
        session.sendToHost(
            MultiplayerAppWire.encode(
                MultiplayerPacket(
                    type = MultiplayerPacketType.RESULT,
                    matchId = pending.match.matchId,
                    round = pending.round.number,
                    value = checkNotNull(pending.round.startsAtMs),
                    payload = MultiplayerGameCodec.encodeResult(report),
                ),
            ),
        )
    }
}

@Suppress("ReturnCount") // Every report needs a isCurrent attempt and one matching completed local outcome.
private fun MultiplayerViewModel.pendingLocalReport(now: Long): LocalReport? {
    val match = state.value.match ?: return null
    val round = match.round ?: return null
    val start = round.startsAtMs ?: return null
    val local = game.state.value
    val result = local.roundResults.lastOrNull() ?: return null
    val isSameAttempt = local.currentRound == round.number && result.target == round.targetId
    val isTerminal = local.isTerminal && local.isNetworkGame
    if (!isSameAttempt || !isTerminal || !reportWindowOpen(round, start, now)) return null
    val outcome =
        when (result.outcome) {
            RoundOutcome.RECOGNIZED -> MultiplayerOutcome.RECOGNIZED
            RoundOutcome.WRITING_DETECTED -> MultiplayerOutcome.WRITING_DETECTED
            RoundOutcome.SKIPPED,
            RoundOutcome.TIMED_OUT -> MultiplayerOutcome.TIMED_OUT
        }
    return LocalReport(
        match,
        round,
        MultiplayerRoundResult(
            playerId = lobby.value.selfId,
            outcome = outcome,
            elapsedMs = result.elapsedMilliseconds.coerceAtMost(round.durationMs),
        ),
    )
}

private fun MultiplayerViewModel.reportWindowOpen(round: MultiplayerRound, start: Long, now: Long): Boolean {
    val isParticipating = !round.isFinalized && lobby.value.selfId in round.participantIds
    val isAccepted = round.results.any { it.playerId == lobby.value.selfId }
    val isDue = now - lastResult >= RESULT_RETRY_MS && startedKey == "$preparedKey:$start"
    return isParticipating && !isAccepted && isDue
}

internal fun MultiplayerViewModel.captureReplay(now: Long) {
    val round = state.value.match?.round ?: return
    if (!canCaptureReplay(round, now)) return
    val replay = game.document.recordedReplay()
    if (replay != null) {
        lastReplay = now
        lastReplayVersion = game.document.version.value
        val isFinished = game.state.value.isTerminal
        isLastReplayFinished = isFinished
        if (isFinished) {
            mutableState.value =
                state.value.copy(replays = ReplayMemoryBudget.retain(state.value.replays, lobby.value.selfId, replay))
        }
        encodeReplay(replay, isFinished)
    }
}

private fun MultiplayerViewModel.canCaptureReplay(round: MultiplayerRound, now: Long): Boolean {
    val local = game.state.value
    val isOwnRound = local.isNetworkGame && lobby.value.selfId in round.participantIds
    val isSameDrawing = local.currentRound == round.number && local.target == round.targetId
    val isUnblocked = !isReplayEncoding && now - lastReplay >= REPLAY_SAMPLE_MS
    val isChanged = lastReplayVersion != game.document.version.value || isLastReplayFinished != local.isTerminal
    val isCurrent = isOwnRound && isSameDrawing
    return isCurrent && isUnblocked && isChanged
}

private fun MultiplayerViewModel.encodeReplay(replay: DrawingReplay, isFinished: Boolean) {
    val key = preparedKey
    isReplayEncoding = true
    viewModelScope.launch {
        try {
            val bytes = withContext(replayDispatcher) { encodeReplayOrNull(replay) }
            if (bytes != null && key == preparedKey) {
                replayTransfer.offer(bytes, isFinished, replayPeers())
            }
        } finally {
            isReplayEncoding = false
        }
    }
}

@Suppress("SwallowedException") // Invalid local recordings omit a replay; recognition and scores remain independent.
private fun encodeReplayOrNull(replay: DrawingReplay): ByteArray? =
    try {
        DrawingReplayCodec.encode(replay)
    } catch (_: IllegalArgumentException) {
        null
    } catch (_: IOException) {
        null
    }

private const val PREPARED_RETRY_MS = 1_000L
private const val RESULT_RETRY_MS = 500L
private const val REPLAY_SAMPLE_MS = 500L
