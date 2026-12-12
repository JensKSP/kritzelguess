/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.multiplayer

import de.koehlerspeyer.games.kritzelguess.R

/** Deadline-based health checks are independent of activity lifecycle and delayed OS callbacks. */
internal fun NearbyMultiplayerSession.tickSession() {
    if (state.value.isDefeated) return
    // A switch can finish turning on after the player returns from Settings or Quick Settings.
    if (state.value.radioIssue != null) {
        if (isForeground && state.value.radioIssue != NearbyRadioIssue.UNAVAILABLE) startRadio()
        return
    }
    val time = now()
    diagnostics.stalls(time)
    outbox.tick(time)
    checkPeerHealth(time)
    expireReservations(time)
    reconnectStartedAt?.let { started ->
        if (time - started >= NearbyLimits.RECONNECT_TIMEOUT_MS) finishHostLoss()
    }
    if (
        state.value.role == LobbyRole.JOINING && time - (joinRequestedAt ?: time) >= NearbyLimits.ADMISSION_TIMEOUT_MS
    ) {
        joinFailed()
    }
    if (reconnectStartedAt != null && handshake.pending.isEmpty()) {
        hostSessionId?.let { found[it] }?.let { request(it, true) }
    }
    handshake.expire(time)
    checkIsolation(time)
}

private fun NearbyMultiplayerSession.checkPeerHealth(time: Long) {
    peerEndpoints.toMap().forEach { (playerId, endpoint) ->
        if (time - (lastSeen[playerId] ?: time) >= NearbyLimits.SUSPECT_INTERVAL_MS) {
            dropConnection(endpoint = endpoint, cause = NearbyDropCause.IDLE)
        } else {
            sendPacket(endpoint, LobbyWire.packet(LobbyWire.HEARTBEAT))
        }
    }
}

private fun NearbyMultiplayerSession.expireReservations(time: Long) {
    disconnectedAt.toMap().forEach { (id, started) ->
        if (time - started >= NearbyLimits.RECONNECT_TIMEOUT_MS) {
            disconnectedAt.remove(id)
            secrets.remove(id)
            revoked.add(id)
            publishState(state.value.copy(players = state.value.players.filterNot { it.id == id }))
            protocol.broadcastRoster()
            restoreAlone()
        }
    }
}

private fun NearbyMultiplayerSession.checkIsolation(time: Long) {
    refreshConnectivity()
    val since = isolatedAt ?: return
    if (!state.value.isInMatch || !state.value.isIsolated) return
    if (time - since >= NearbyLimits.RECONNECT_TIMEOUT_MS) markSessionDefeated()
}

// The fixed host owns the match: its permanent loss never elects a successor.
private fun NearbyMultiplayerSession.finishHostLoss() {
    if (state.value.isInMatch) {
        markSessionDefeated()
    } else {
        close()
        open()
        notice(R.string.mp_connection_closed)
    }
}
