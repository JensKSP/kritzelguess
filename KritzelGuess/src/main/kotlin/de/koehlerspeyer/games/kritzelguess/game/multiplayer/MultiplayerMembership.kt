/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.game.multiplayer

import androidx.lifecycle.viewModelScope
import de.koehlerspeyer.games.kritzelguess.multiplayer.LobbyRole
import de.koehlerspeyer.games.kritzelguess.multiplayer.MultiplayerLobbyState
import kotlinx.coroutines.launch

internal fun MultiplayerViewModel.membershipChanged(value: MultiplayerLobbyState) {
    value.players.forEach { knownPlayerNames[it.id] = it.name }
    val missing = value.missingPlayerIds.mapNotNull { knownPlayerNames[it] }
    mutableState.value = state.value.copy(missingPlayerNames = missing)
    val key = membershipKey(value)
    val previousKey = rosterKey
    rosterKey = key
    if (holdDisconnectedSession(value)) return
    if (key == previousKey) {
        synchronizePause()
        return
    }
    mutableState.value = state.value.retainLobbyMembers(value)
    applyMembershipRole(value)
    synchronizePause()
    knownHostId = value.hostId
    knownHostEpoch = value.hostEpoch
}

private fun MultiplayerViewModel.holdDisconnectedSession(value: MultiplayerLobbyState): Boolean {
    val match = state.value.match
    val isCommitted = match?.isFinalOutcomeCommitted == true
    return when {
        value.isDefeated && !isCommitted -> {
            pauseSharedRound()
            mutableState.value = state.value.copy(isConnectionDefeat = true)
            true
        }
        !hasSessionCompanion(value.players.filter { it.isConnected }.map { it.id }.toSet()) &&
            match != null &&
            !isCommitted -> {
            holdIsolatedMatch(match)
            true
        }
        else -> {
            false
        }
    }
}

private fun MultiplayerViewModel.holdIsolatedMatch(match: MultiplayerMatchState) {
    pauseSharedRound()
    val paused = engine?.pause(sessionNowMs()) ?: match.copy(pausedAtMs = match.pausedAtMs ?: sessionNowMs())
    mutableState.value = state.value.copy(match = paused)
}

private fun membershipKey(value: MultiplayerLobbyState): String {
    val authority = "${value.role}:${value.hostEpoch}:${value.isMigrating}"
    val loss = "${value.isIsolated}:${value.isDefeated}:${value.missingPlayerIds}"
    return "$authority:$loss:" + value.players.joinToString { "${it.id}:${it.isConnected}" }
}

private fun MultiplayerViewModel.applyMembershipRole(value: MultiplayerLobbyState) {
    when {
        value.isHost && state.value.match != null && engine == null -> {
            beginRecovery()
        }
        value.isHost -> {
            reconcileHostedMembers(value)
        }
        value.role == LobbyRole.GUEST -> {
            engine = null
            reportedReadyKey = ""
            requestHostState(value)
        }
        value.role in setOf(LobbyRole.ALONE, LobbyRole.CLOSED) && !value.isMigrating -> {
            if (state.value.match?.isFinalOutcomeCommitted == false) {
                pauseSharedRound()
                mutableState.value = state.value.copy(isConnectionDefeat = true)
            }
        }
    }
}

private fun MultiplayerViewModel.requestHostState(source: MultiplayerLobbyState) {
    viewModelScope.launch {
        // Previous hosts ignore this optional payload. During a match, request the checkpoint immediately.
        val payload =
            if (source.isInMatch || state.value.match != null) byteArrayOf() else fingerprint.await().toByteArray()
        if (lobby.value.stillReceivingFrom(source)) {
            session.sendToHost(
                MultiplayerAppWire.encode(
                    MultiplayerPacket(type = MultiplayerPacketType.STATE_REQUEST, payload = payload),
                ),
            )
        }
    }
}

private fun MultiplayerViewModel.reconcileHostedMembers(value: MultiplayerLobbyState) {
    val current = engine
    if (current == null) {
        broadcastLobby()
    } else {
        current.state.players.forEach { player ->
            val peer = value.players.firstOrNull { it.id == player.id }
            if (peer == null && !value.isMigrating) {
                current.forfeit(player.id)
            } else if (peer != null) {
                current.setConnected(playerId = player.id, isConnected = peer.isConnected)
            }
        }
        publish(current.state)
    }
}
