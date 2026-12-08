/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.game.multiplayer

import android.os.SystemClock
import de.koehlerspeyer.games.kritzelguess.R

internal class MultiplayerRecoveryState {
    var isActive = false
    var startedAtMs = 0L
    var lastRequestAtMs = 0L
    val checkpoints = mutableMapOf<String, MultiplayerMatchState>()
}

internal fun MultiplayerViewModel.beginRecovery() {
    val match = state.value.match ?: return
    if (!recovery.isActive) {
        recovery.isActive = true
        recovery.startedAtMs = SystemClock.elapsedRealtime()
        recovery.lastRequestAtMs = 0
        recovery.checkpoints.clear()
        val paused = match.copy(pausedAtMs = match.pausedAtMs ?: sessionNowMs())
        mutableState.value = state.value.copy(match = paused)
        recovery.checkpoints[lobby.value.selfId] = paused
        game.pauseNetworkRound()
    }
}

internal fun MultiplayerViewModel.sendCheckpoint(recipient: String) {
    val match = state.value.match ?: return
    session.sendToPlayer(
        recipient,
        MultiplayerAppWire.encode(
            MultiplayerPacket(
                type = MultiplayerPacketType.CHECKPOINT,
                matchId = match.matchId,
                payload = MultiplayerGameCodec.encodeState(match),
            ),
        ),
    )
}

internal fun MultiplayerViewModel.receiveCheckpoint(sender: String, packet: MultiplayerPacket) {
    val checkpoint = MultiplayerGameCodec.decodeState(packet.payload) ?: return
    val local = state.value.match ?: return
    val knownIds = local.players.map { it.id }.toSet()
    val isSameMatch = checkpoint.matchId == local.matchId && packet.matchId == local.matchId
    val isKnownRoster = checkpoint.players.all { it.id in knownIds }
    if (recovery.isActive && isSameMatch && isKnownRoster) {
        recovery.checkpoints[sender] = checkpoint
    }
}

internal fun MultiplayerViewModel.advanceRecovery(localNow: Long) {
    if (!recovery.isActive || !lobby.value.isHost || lobby.value.isDefeated) return
    if (localNow - recovery.lastRequestAtMs >= CHECKPOINT_REQUEST_MS) {
        recovery.lastRequestAtMs = localNow
        session.broadcast(MultiplayerAppWire.encode(MultiplayerPacket(type = MultiplayerPacketType.STATE_REQUEST)))
    }
    val isCollected = localNow - recovery.startedAtMs >= CHECKPOINT_COLLECTION_MS
    val hasActivePeers = hasRecoveredActivePlayers()
    if (isCollected && hasActivePeers) {
        restoreCollectedCheckpoint()
    }
}

private fun MultiplayerViewModel.hasRecoveredActivePlayers(): Boolean {
    val match = state.value.match ?: return false
    val members = lobby.value.players
    val connected = connectedMemberIds()
    val retained = members.map { it.id }.toSet()
    val required = match.activePlayers.filter { it.id in retained }
    return hasSessionCompanion(connected) && required.all { it.id in connected }
}

private fun MultiplayerViewModel.restoreCollectedCheckpoint() {
    val previous = state.value.match ?: return
    val chosen =
        recovery.checkpoints.values.maxWithOrNull(
            compareBy<MultiplayerMatchState> { it.hostEpoch }.thenBy { it.revision },
        ) ?: previous
    val pauseAt = listOfNotNull(previous.pausedAtMs, chosen.pausedAtMs).minOrNull() ?: sessionNowMs()
    val restored =
        MultiplayerMatchEngine.restore(
            checkpoint = chosen.copy(pausedAtMs = pauseAt),
            nowMs = sessionNowMs(),
            hostEpoch = lobby.value.hostEpoch,
        )
    engine = restored
    restored.state.players.forEach { player ->
        val peer = lobby.value.players.firstOrNull { it.id == player.id }
        if (peer == null) {
            restored.forfeit(player.id)
        } else {
            restored.setConnected(playerId = player.id, isConnected = peer.isConnected)
        }
    }
    val isSharedAttempt =
        recovery.checkpoints.values.all { candidate ->
            candidate.round?.number == chosen.round?.number &&
                candidate.round?.targetId == chosen.round?.targetId &&
                candidate.round?.startsAtMs == chosen.round?.startsAtMs
        }
    recovery.isActive = false
    recovery.checkpoints.clear()
    prepared.clear()
    scheduleAcks.clear()
    if (!isSharedAttempt && !restored.state.isMatchFinished && restored.state.round?.isFinalized == false) {
        restored.cancelRound()
        mutableState.value = state.value.copy(notice = R.string.mp_recovery_restart)
        prepareNextRound()
        mutableState.value = state.value.copy(notice = R.string.mp_recovery_restart)
    } else {
        publish(restored.state)
    }
    synchronizePause()
}

private const val CHECKPOINT_REQUEST_MS = 500L
private const val CHECKPOINT_COLLECTION_MS = 1_000L
