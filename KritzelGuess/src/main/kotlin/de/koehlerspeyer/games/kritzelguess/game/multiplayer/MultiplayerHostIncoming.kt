/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.game.multiplayer

import de.koehlerspeyer.games.kritzelguess.R

internal suspend fun MultiplayerViewModel.receiveGuestPacket(sender: String, packet: MultiplayerPacket) {
    when (packet.type) {
        MultiplayerPacketType.READY -> if (packet.value in 0L..1L) receiveLobbyStatus(sender, packet)
        MultiplayerPacketType.PREPARED -> receivePrepared(sender, packet)
        MultiplayerPacketType.PING -> receivePing(sender, packet)
        MultiplayerPacketType.SCHEDULE_ACK -> receiveScheduleAck(sender, packet)
        MultiplayerPacketType.RESULT -> receiveResult(sender, packet)
        MultiplayerPacketType.NEXT_READY -> receiveNextReady(sender, packet)
        MultiplayerPacketType.STATE_REQUEST -> receiveStateRequest(sender, packet)
        MultiplayerPacketType.CHECKPOINT -> receiveCheckpoint(sender, packet)
        MultiplayerPacketType.REPLAY,
        MultiplayerPacketType.REPLAY_ACK -> receiveReplay(sender, packet)
        MultiplayerPacketType.LOBBY,
        MultiplayerPacketType.LOBBY_MISMATCHES,
        MultiplayerPacketType.MATCH,
        MultiplayerPacketType.PONG,
        MultiplayerPacketType.RETURN_LOBBY -> Unit
    }
}

private suspend fun MultiplayerViewModel.receiveLobbyStatus(sender: String, packet: MultiplayerPacket) {
    if (state.value.match != null) return
    val source = lobby.value
    val isCompatible = packet.payload.toString(Charsets.UTF_8) == fingerprint.await()
    val current = lobby.value
    val isHosting = current.isHost && current.selfId == source.selfId && current.hostEpoch == source.hostEpoch
    val isGuest = sender != current.selfId && current.players.any { it.id == sender && it.isConnected }
    if (isHosting && isGuest && state.value.match == null) {
        val isReady = if (packet.type == MultiplayerPacketType.READY) packet.value == 1L else null
        val previous = state.value.incompatible
        mutableState.value = state.value.guestStatus(id = sender, isCompatible = isCompatible, isReady = isReady)
        broadcastLobby()
        val conflicts = state.value.incompatible
        if (previous != conflicts || isReady == null && conflicts.isNotEmpty()) {
            val report =
                MultiplayerPacket(
                    type = MultiplayerPacketType.LOBBY_MISMATCHES,
                    payload = MultiplayerAppWire.encodeMismatches(conflicts),
                )
            session.broadcast(MultiplayerAppWire.encode(report))
        }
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
        markNextReady(sender)
        maybeAdvance()
    }
}

private suspend fun MultiplayerViewModel.receiveStateRequest(sender: String, packet: MultiplayerPacket) {
    val current = engine?.state
    if (current == null) {
        // Legacy guests send an empty request and reveal their fingerprint only when they tap Ready.
        if (packet.payload.isEmpty()) broadcastLobby() else receiveLobbyStatus(sender, packet)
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
