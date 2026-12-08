/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.game.multiplayer

import de.koehlerspeyer.games.kritzelguess.R

internal suspend fun MultiplayerViewModel.receiveGuestPacket(sender: String, packet: MultiplayerPacket) {
    when (packet.type) {
        MultiplayerPacketType.READY -> receiveReady(sender, packet)
        MultiplayerPacketType.PREPARED -> receivePrepared(sender, packet)
        MultiplayerPacketType.PING -> receivePing(sender, packet)
        MultiplayerPacketType.SCHEDULE_ACK -> receiveScheduleAck(sender, packet)
        MultiplayerPacketType.RESULT -> receiveResult(sender, packet)
        MultiplayerPacketType.NEXT_READY -> receiveNextReady(sender, packet)
        MultiplayerPacketType.STATE_REQUEST -> receiveStateRequest(sender)
        MultiplayerPacketType.CHECKPOINT -> receiveCheckpoint(sender, packet)
        MultiplayerPacketType.REPLAY,
        MultiplayerPacketType.REPLAY_ACK -> receiveReplay(sender, packet)
        MultiplayerPacketType.LOBBY,
        MultiplayerPacketType.MATCH,
        MultiplayerPacketType.PONG,
        MultiplayerPacketType.RETURN_LOBBY -> Unit
    }
}

private suspend fun MultiplayerViewModel.receiveReady(sender: String, packet: MultiplayerPacket) {
    if (state.value.match != null || packet.value !in 0L..1L) return
    if (packet.payload.toString(Charsets.UTF_8) == fingerprint.await()) {
        markReady(sender, packet.value == 1L)
    } else {
        mutableState.value = state.value.copy(notice = R.string.mp_incompatible)
    }
}

@Suppress("ReturnCount") // Preparation reports are independently bound to match, roster, target and fingerprint.
private suspend fun MultiplayerViewModel.receivePrepared(sender: String, packet: MultiplayerPacket) {
    val match = engine?.state ?: return
    val round = match.round ?: return
    val isValidAttempt = packet.matches(match) && match.phase == MultiplayerMatchPhase.PREPARING
    if (!isValidAttempt || sender !in round.participantIds) return
    val readiness = packet.payload.toString(Charsets.UTF_8).split('|', limit = 2)
    if (readiness.size != 2 || readiness[1] != round.targetId) return
    if (readiness[0] == fingerprint.await()) {
        prepared += sender
    } else {
        mutableState.value = state.value.copy(notice = R.string.mp_incompatible)
    }
}

private fun MultiplayerViewModel.receivePing(sender: String, packet: MultiplayerPacket) {
    if (packet.value >= 0) {
        session.sendToPlayer(
            sender,
            MultiplayerAppWire.encode(
                MultiplayerPacket(
                    type = MultiplayerPacketType.PONG,
                    value = packet.value,
                    payload = MultiplayerAppWire.longBytes(sessionNowMs()),
                ),
            ),
        )
    }
}

private fun MultiplayerViewModel.receiveScheduleAck(sender: String, packet: MultiplayerPacket) {
    val match = engine?.state ?: return
    val round = match.round ?: return
    val isValidPhase = packet.matches(match) && match.phase == MultiplayerMatchPhase.COUNTDOWN
    val isValidMember = packet.value == round.startsAtMs && sender in round.participantIds
    if (isValidPhase && isValidMember) {
        scheduleAcks += sender
    }
}

@Suppress("ReturnCount") // Sender/attempt guards reject peer input before applying a score report.
private fun MultiplayerViewModel.receiveResult(sender: String, packet: MultiplayerPacket) {
    val current = engine ?: return
    val round = current.state.round ?: return
    val isValidAttempt = packet.matches(current.state) && packet.value == round.startsAtMs
    if (!isValidAttempt || sender !in round.participantIds) return
    val result = MultiplayerGameCodec.decodeResult(packet.payload) ?: return
    if (result.playerId == sender) {
        synchronizePause()
        current.recordResult(
            playerId = sender,
            outcome = result.outcome,
            elapsedMs = result.elapsedMs,
            receivedAtMs = sessionNowMs(),
        )
        // Duplicates still acknowledge the already accepted result without rescoring it.
        publish(current.state)
    }
}

private fun MultiplayerViewModel.receiveNextReady(sender: String, packet: MultiplayerPacket) {
    val match = engine?.state ?: return
    val isValidPhase = packet.matches(match) && match.phase == MultiplayerMatchPhase.REVEAL
    if (isValidPhase && match.activePlayers.any { it.id == sender }) {
        markReady(sender, true)
        maybeAdvance()
    }
}

private fun MultiplayerViewModel.receiveStateRequest(sender: String) {
    val current = engine?.state
    if (current == null) {
        broadcastLobby()
    } else {
        session.sendToPlayer(
            sender,
            MultiplayerAppWire.encode(
                MultiplayerPacket(
                    type = MultiplayerPacketType.MATCH,
                    matchId = current.matchId,
                    payload = MultiplayerGameCodec.encodeState(current),
                ),
            ),
        )
    }
}
