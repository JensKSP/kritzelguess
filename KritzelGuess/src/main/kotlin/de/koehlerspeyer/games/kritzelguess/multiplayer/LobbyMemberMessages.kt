/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.multiplayer

import de.koehlerspeyer.games.kritzelguess.R
import java.io.DataInputStream
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Messages available only after identity and membership have been authenticated. */
internal class LobbyMemberMessages(private val owner: NearbyMultiplayerSession) {
    fun application(sender: String, input: DataInputStream) {
        val body = with(LobbyWire) { input.blob() }
        require(input.available() == 0)
        if (!owner.mutableMessages.tryEmit(MultiplayerMessage(sender, body))) {
            owner.notice(R.string.mp_connection_failed)
        }
    }

    fun updateRoster(sender: String, input: DataInputStream) {
        val state = owner.state.value
        require(sender == state.hostId && !state.isHost)
        val players = with(LobbyWire) { input.players() }
        val isInMatch = input.readBoolean()
        require(input.available() == 0 && players.any { it.id == state.selfId })
        owner.peerEndpoints[sender]?.let { endpoint ->
            owner.diagnostics.roster(
                endpoint = endpoint,
                isIncoming = true,
                members = players.size,
                missing = players.count { !it.isConnected },
            )
        }
        owner.publishState(
            state.copy(
                players = players,
                isInMatch = isInMatch,
            ),
        )
        owner.refreshConnectivity()
        owner.stopDiscovery()
    }

    /** A guest's new name or symbol. A symbol someone else already wears is refused and the old one stays. */
    fun updateProfile(sender: String, input: DataInputStream) {
        val state = owner.state.value
        require(state.isHost)
        val name =
            LobbyWire.safeName(
                value = input.readUTF(),
                maxBytes = NearbyLimits.NAME_BYTES,
                maxCharacters = NearbyLimits.NICKNAME_CHARACTERS,
            )
        val symbol = with(LobbyWire) { input.symbol() }
        require(input.available() == 0 && name.isNotBlank())
        val others = state.players.filterNot { it.id == sender }
        val unique = LobbyNames.forRoster(name, others.map(LobbyPlayer::name))
        val isSymbolFree = !state.isInMatch && symbol !in others.map(LobbyPlayer::symbol)
        owner.publishState(
            state.copy(
                players =
                    state.players.map { player ->
                        if (player.id != sender) {
                            player
                        } else {
                            player.copy(name = unique, symbol = if (isSymbolFree) symbol else player.symbol)
                        }
                    },
            ),
        )
        owner.protocol.broadcastRoster()
    }

    fun closedByHost(endpoint: String, sender: String, type: Int, input: DataInputStream) {
        val state = owner.state.value
        require(sender == state.hostId && !state.isHost && input.available() == 0)
        owner.sendPacket(endpoint, LobbyWire.packet(LobbyWire.ACK))
        if (type == LobbyWire.CLOSE && state.isInMatch) {
            owner.markSessionDefeated()
            owner.notice(R.string.mp_connection_closed)
        } else if (state.isInMatch) {
            owner.markSessionDefeated()
            owner.notice(R.string.mp_connection_removed)
        } else {
            owner.close()
            owner.open()
            owner.notice(
                if (type == LobbyWire.REMOVE) R.string.mp_connection_removed else R.string.mp_connection_closed,
            )
        }
    }

    fun left(endpoint: String, sender: String, input: DataInputStream) {
        val state = owner.state.value
        require(state.isHost && input.available() == 0)
        owner.sendPacket(endpoint, LobbyWire.packet(LobbyWire.ACK))
        owner.secrets.remove(sender)
        owner.revoked.add(sender)
        owner.peerEndpoints.remove(sender)
        owner.endpointPlayers.remove(endpoint)
        owner.disconnectedAt.remove(sender)
        owner.publishState(state.copy(players = state.players.filterNot { it.id == sender }))
        owner.protocol.broadcastRoster()
        owner.scope.launch {
            delay(NearbyLimits.DISCONNECT_DRAIN_MS)
            owner.client.disconnectFromEndpoint(endpoint)
        }
        owner.restoreAlone()
    }
}
