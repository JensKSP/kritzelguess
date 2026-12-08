/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.multiplayer

import java.io.DataInputStream

/** Lobby control frames stay private; only admitted application messages reach the game. */
internal class LobbyProtocol(private val owner: NearbyMultiplayerSession) {
    private val members = LobbyMemberMessages(owner)

    fun received(endpoint: String, bytes: ByteArray) {
        val isValid =
            LobbyWire.parse(bytes) { type, input ->
                when (type) {
                    LobbyWire.WELCOME -> welcome(endpoint, input)
                    LobbyWire.CHALLENGE -> challenge(endpoint, input)
                    LobbyWire.PROOF -> prove(endpoint, input)
                    else -> admitted(endpoint, type, input)
                }
            }
        if (isValid) owner.endpointPlayers[endpoint]?.let { owner.lastSeen[it] = owner.now() }
    }

    fun admit(endpoint: String, pending: PendingConnection) {
        val identity = pending.identity
        val state = owner.state.value
        val isRoleUnavailable = state.role !in listOf(LobbyRole.ALONE, LobbyRole.HOST)
        val isNewAdmissionClosed =
            !pending.isResume && (state.isInMatch || state.players.size >= NearbyLimits.MAX_PLAYERS)
        if (isRoleUnavailable || isNewAdmissionClosed) {
            owner.client.disconnectFromEndpoint(endpoint)
            return
        }
        val secret =
            if (pending.isResume) {
                owner.secrets[identity.playerId] ?: return
            } else {
                LobbyWire.secret()
            }
        owner.peerEndpoints.remove(identity.playerId)?.let { previous ->
            owner.endpointPlayers.remove(previous)
            if (previous != endpoint) owner.client.disconnectFromEndpoint(previous)
        }
        owner.secrets[identity.playerId] = secret
        owner.peerEndpoints[identity.playerId] = endpoint
        owner.endpointPlayers[endpoint] = identity.playerId
        owner.lastSeen[identity.playerId] = owner.now()
        owner.disconnectedAt.remove(identity.playerId)
        val others = state.players.filterNot { it.id == identity.playerId }
        val name = LobbyNames.forRoster(identity.name, taken = others.map(LobbyPlayer::name))
        // A returning player keeps the symbol they wore; a new one gets theirs unless someone already has it.
        val wanted = state.players.firstOrNull { it.id == identity.playerId }?.symbol ?: identity.symbol
        val symbol = PlayerSymbol.forRoster(wanted, taken = others.map(LobbyPlayer::symbol))
        val players = others + LobbyPlayer(id = identity.playerId, name = name, symbol = symbol)
        owner.publishState(
            state.copy(
                role = LobbyRole.HOST,
                hostId = state.selfId,
                players = players,
                verification = null,
                notice = null,
            ),
        )
        owner.handshake.activeGenerations[endpoint] = pending.generation
        owner.handshake.pending.remove(endpoint)
        owner.stopDiscovery()
        owner.sendPacket(
            endpoint,
            LobbyWire.packet(LobbyWire.WELCOME) {
                with(LobbyWire) {
                    uuid(owner.ownSessionId)
                    uuid(state.selfId)
                    blob(secret)
                }
                writeUTF(state.lobbyName)
                with(LobbyWire) { players(players) }
                writeBoolean(state.isInMatch)
            },
        )
        owner.refreshConnectivity()
        broadcastRoster()
        NearbySessionService.start(owner.context)
    }

    fun broadcastRoster() {
        if (!owner.state.value.isHost) return
        val bytes =
            LobbyWire.packet(LobbyWire.ROSTER) {
                with(LobbyWire) { players(owner.state.value.players) }
                writeBoolean(owner.state.value.isInMatch)
            }
        owner.peerEndpoints.values.toList().forEach { endpoint ->
            owner.diagnostics.roster(
                endpoint = endpoint,
                isIncoming = false,
                members = owner.state.value.players.size,
                missing = owner.state.value.players.count { !it.isConnected },
            )
            owner.sendPacket(endpoint, bytes)
        }
    }

    fun disconnected(endpoint: String) {
        owner.outbox.remove(endpoint)
        owner.handshake.activeGenerations.remove(endpoint)
        val pending = owner.handshake.pending.remove(endpoint)
        if (owner.state.value.verification?.endpointId == endpoint) {
            owner.publishState(owner.state.value.copy(verification = null))
        }
        val playerId = owner.endpointPlayers.remove(endpoint)
        if (playerId == null) {
            if (pending != null && !pending.isIncoming && !pending.isResume) owner.joinFailed()
            return
        }
        if (owner.peerEndpoints[playerId] != endpoint) return
        owner.peerEndpoints.remove(playerId)
        val state = owner.state.value
        owner.publishState(
            state.copy(
                players =
                    state.players.map {
                        if (it.id == playerId) it.copy(isConnected = false) else it
                    },
            ),
        )
        owner.refreshConnectivity()
        if (state.isHost) {
            owner.disconnectedAt.putIfAbsent(playerId, owner.now())
            broadcastRoster()
        } else if (state.role == LobbyRole.GUEST && playerId == state.hostId) {
            if (owner.reconnectStartedAt == null) owner.reconnectStartedAt = owner.now()
            owner.startRadio()
            owner.hostSessionId?.let { owner.found[it] }?.let { owner.request(it, true) }
        }
    }

    private fun welcome(endpoint: String, input: DataInputStream) {
        val pending = owner.handshake.pending[endpoint] ?: return
        require(!pending.isIncoming)
        with(LobbyWire) {
            val sessionId = input.uuid()
            val hostId = input.uuid()
            val secret = input.blob(NearbyLimits.SECRET_BYTES)
            val name = input.readUTF()
            val players = input.players()
            val isInMatch = input.readBoolean()
            require(
                input.available() == 0 &&
                    secret.size == NearbyLimits.SECRET_BYTES &&
                    sessionId == pending.identity.sessionId,
            )
            require(players.any { it.id == owner.state.value.selfId } && players.any { it.id == hostId })
            require(hostId == pending.identity.playerId)
            if (pending.isResume) {
                require(sameProof(first = secret, second = owner.reconnectSecret ?: byteArrayOf()))
            }
            owner.hostSessionId = sessionId
            owner.reconnectSecret = secret
            owner.reconnectStartedAt = null
            owner.joinRequestedAt = null
            owner.peerEndpoints[hostId] = endpoint
            owner.endpointPlayers[endpoint] = hostId
            owner.lastSeen[hostId] = owner.now()
            owner.publishState(
                owner.state.value.copy(
                    role = LobbyRole.GUEST,
                    hostId = hostId,
                    joinedLobbyName = name,
                    players = players,
                    verification = null,
                    notice = null,
                    isInMatch = isInMatch,
                ),
            )
            owner.handshake.activeGenerations[endpoint] = pending.generation
            owner.handshake.pending.remove(endpoint)
            owner.stopAdvertising()
            owner.stopDiscovery()
            owner.refreshConnectivity()
            NearbySessionService.start(owner.context)
        }
    }

    private fun challenge(endpoint: String, input: DataInputStream) {
        val pending = owner.handshake.pending[endpoint] ?: return
        require(!pending.isIncoming && pending.isResume)
        val nonce = with(LobbyWire) { input.blob(NearbyLimits.SECRET_BYTES) }
        require(nonce.size == NearbyLimits.SECRET_BYTES)
        val proof =
            LobbyWire.proof(
                secret = checkNotNull(owner.reconnectSecret),
                nonce = nonce,
                token = pending.token,
                sessionId = checkNotNull(owner.hostSessionId),
                playerId = owner.state.value.selfId,
            )
        require(input.available() == 0)
        owner.sendPacket(endpoint, LobbyWire.packet(LobbyWire.PROOF) { with(LobbyWire) { blob(proof) } })
    }

    private fun prove(endpoint: String, input: DataInputStream) {
        val pending = owner.handshake.pending[endpoint] ?: return
        require(pending.isIncoming && pending.isResume)
        val actual = with(LobbyWire) { input.blob(NearbyLimits.SECRET_BYTES) }
        require(input.available() == 0)
        val identity = pending.identity
        val started = owner.disconnectedAt[identity.playerId]
        require(
            identity.playerId !in owner.revoked &&
                (started == null || owner.now() - started < NearbyLimits.RECONNECT_TIMEOUT_MS),
        )
        val expected =
            LobbyWire.proof(
                secret = checkNotNull(owner.secrets[identity.playerId]),
                nonce = pending.nonce,
                token = pending.token,
                sessionId = owner.ownSessionId,
                playerId = identity.playerId,
            )
        require(LobbyWire.sameProof(first = actual, second = expected))
        admit(endpoint, pending)
    }

    private fun admitted(endpoint: String, type: Int, input: DataInputStream) {
        val sender = owner.endpointPlayers[endpoint] ?: return
        require(owner.peerEndpoints[sender] == endpoint)
        when (type) {
            LobbyWire.HEARTBEAT,
            LobbyWire.ACK -> require(input.available() == 0)
            LobbyWire.APPLICATION -> members.application(sender, input)
            LobbyWire.ROSTER -> members.updateRoster(sender, input)
            LobbyWire.NAME -> members.updateProfile(sender, input)
            LobbyWire.REMOVE,
            LobbyWire.CLOSE -> members.closedByHost(endpoint = endpoint, sender = sender, type = type, input = input)
            LobbyWire.LEAVE -> members.left(endpoint, sender, input)
            else -> error("Unknown lobby message")
        }
    }
}
