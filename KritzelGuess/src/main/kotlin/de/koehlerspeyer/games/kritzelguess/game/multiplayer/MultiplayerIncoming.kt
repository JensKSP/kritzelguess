/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.game.multiplayer

import android.os.SystemClock
import de.koehlerspeyer.games.kritzelguess.R
import de.koehlerspeyer.games.kritzelguess.multiplayer.LobbyRole
import de.koehlerspeyer.games.kritzelguess.multiplayer.MultiplayerLobbyState

/** Sender validation precedes every mutation of authoritative game or readiness state. */
internal suspend fun MultiplayerViewModel.receivePacket(sender: String, bytes: ByteArray) {
    val isHost = lobby.value.isHost
    val isMember = lobby.value.players.any { it.id == sender && it.isConnected }
    val isExpectedSender = isHost || lobby.value.role == LobbyRole.GUEST && sender == lobby.value.hostId
    if (!isMember || !isExpectedSender) return
    val packet = MultiplayerAppWire.decode(bytes) ?: return
    if (isHost) {
        receiveGuestPacket(sender, packet)
    } else {
        receiveHostPacket(sender, packet)
    }
}

private suspend fun MultiplayerViewModel.receiveHostPacket(sender: String, packet: MultiplayerPacket) {
    when (packet.type) {
        MultiplayerPacketType.LOBBY -> receiveLobby(packet)
        MultiplayerPacketType.MATCH -> receiveMatch(packet)
        MultiplayerPacketType.PONG -> receivePong(packet)
        MultiplayerPacketType.RETURN_LOBBY -> resetMatch()
        MultiplayerPacketType.STATE_REQUEST -> sendCheckpoint(sender)
        MultiplayerPacketType.REPLAY,
        MultiplayerPacketType.REPLAY_ACK -> receiveReplay(sender, packet)
        MultiplayerPacketType.READY,
        MultiplayerPacketType.PREPARED,
        MultiplayerPacketType.PING,
        MultiplayerPacketType.SCHEDULE_ACK,
        MultiplayerPacketType.RESULT,
        MultiplayerPacketType.NEXT_READY,
        MultiplayerPacketType.CHECKPOINT -> Unit
    }
}

internal fun MultiplayerViewModel.receiveReplay(sender: String, packet: MultiplayerPacket) {
    val round = state.value.match?.round ?: return
    replayTransfer.receive(
        sender = sender,
        packet = packet,
        allowedIds = round.participantIds.toSet(),
        host = lobby.value.isHost,
        peers = replayPeers(),
    )
}

// Nearby assigns a fresh selfId on every open, even when rejoining the same host.
internal fun MultiplayerLobbyState.stillReceivingFrom(source: MultiplayerLobbyState): Boolean =
    role == LobbyRole.GUEST &&
        selfId == source.selfId &&
        hostId == source.hostId &&
        players.any { it.id == hostId && it.isConnected }

private suspend fun MultiplayerViewModel.receiveLobby(packet: MultiplayerPacket) {
    val source = lobby.value
    val configuration = MultiplayerAppWire.decodeLobby(packet.payload)
    // The fingerprint precedes the versioned settings, so even an older host can show the update notice.
    val remote = configuration?.fingerprint ?: MultiplayerAppWire.lobbyFingerprint(packet.payload) ?: return
    val local = fingerprint.await()
    if (!lobby.value.stillReceivingFrom(source)) return
    if (configuration == null) {
        if (remote != local) {
            hostFingerprint = remote
            mutableState.value = state.value.copy(notice = R.string.mp_incompatible)
        }
    } else {
        applyLobbySettings(packet, configuration, isCompatible = remote == local)
    }
}

private fun MultiplayerViewModel.applyLobbySettings(
    packet: MultiplayerPacket,
    configuration: MultiplayerLobbyConfiguration,
    isCompatible: Boolean,
) {
    val current = state.value.match
    val currentStart = current?.round?.startsAtMs ?: 0
    val isSameAttempt = current == null || packet.matches(current) && packet.value == currentStart
    val isSameSettings = current == null || current.settings == configuration.settings
    val memberIds = lobby.value.players.map { it.id }.toSet()
    val isReadyMembers = memberIds.containsAll(configuration.ready)
    if (isSameAttempt && isSameSettings && isReadyMembers) {
        hostFingerprint = configuration.fingerprint
        mutableState.value =
            state.value.copy(
                settings = configuration.settings,
                ready = configuration.ready,
                notice = if (isCompatible) null else R.string.mp_incompatible,
            )
    }
}

private fun MultiplayerViewModel.receiveMatch(packet: MultiplayerPacket) {
    val match = MultiplayerGameCodec.decodeState(packet.payload) ?: return
    val previous = state.value.match
    val isSameMatch = previous == null || previous.matchId == match.matchId
    val isRecent =
        previous == null ||
            match.hostEpoch > previous.hostEpoch ||
            match.hostEpoch == previous.hostEpoch && previous.revision <= match.revision
    val members = lobby.value.players.map { it.id }.toSet()
    val isValidPlayers =
        lobby.value.selfId in match.players.map { it.id } && match.players.all { it.id in members || it.isForfeited }
    val isValidEnvelope = packet.matchId == match.matchId && isSameMatch
    if (isValidEnvelope && isRecent && isValidPlayers) {
        session.setInMatch(true)
        applyMatch(match)
    }
}

@Suppress("ReturnCount") // Reject malformed clock samples before any arithmetic or state mutation.
private fun MultiplayerViewModel.receivePong(packet: MultiplayerPacket) {
    val now = SystemClock.elapsedRealtime()
    if (packet.value < 0 || packet.value > now || now - packet.value > MAX_CLOCK_SAMPLE_RTT_MS) return
    val hostNow = MultiplayerAppWire.readLong(packet.payload) ?: return
    if (hostNow < 0 || hostNow > Long.MAX_VALUE - MAX_CLOCK_SAMPLE_RTT_MS) return
    val uncertainty = (now - packet.value + 1) / 2
    if (uncertainty <= state.value.clockUncertaintyMs) {
        val midpoint = packet.value + (now - packet.value) / 2
        mutableState.value = state.value.copy(clockOffsetMs = hostNow - midpoint, clockUncertaintyMs = uncertainty)
    }
}

internal fun MultiplayerPacket.matches(match: MultiplayerMatchState): Boolean =
    matchId == match.matchId && round == match.round?.number

private const val MAX_CLOCK_SAMPLE_RTT_MS = 5_000L
