/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.game.multiplayer

import de.koehlerspeyer.games.kritzelguess.multiplayer.LobbyRole
import de.koehlerspeyer.games.kritzelguess.multiplayer.MultiplayerLobbyState

/** Only the current roster can block Start. A host confirms readiness by pressing Start. */
internal fun MultiplayerUiState.canStart(lobby: MultiplayerLobbyState): Boolean =
    match == null &&
        lobby.isHost &&
        lobby.players.size >= MultiplayerLimits.MIN_PLAYERS &&
        lobby.players.all { it.isConnected && (it.id == lobby.selfId || it.id in ready && it.id !in incompatible) }

/** A roster change leaves the choices of other connected players intact. Match readiness is separate. */
internal fun MultiplayerUiState.retainLobbyMembers(lobby: MultiplayerLobbyState): MultiplayerUiState {
    if (match != null) return this
    val isGroup = lobby.isHost || lobby.role == LobbyRole.GUEST
    val connected = lobby.players.filter { isGroup && it.isConnected && it.id != lobby.hostId }.map { it.id }.toSet()
    return copy(ready = ready.intersect(connected), incompatible = incompatible.intersect(connected))
}

/** A state request can report compatibility but never counts as a Ready tap. */
internal fun MultiplayerUiState.guestStatus(id: String, isCompatible: Boolean, isReady: Boolean?): MultiplayerUiState {
    val nextReady =
        when {
            !isCompatible || isReady == false -> ready - id
            isReady == true -> ready + id
            else -> ready
        }
    return copy(ready = nextReady, incompatible = if (isCompatible) incompatible - id else incompatible + id)
}
