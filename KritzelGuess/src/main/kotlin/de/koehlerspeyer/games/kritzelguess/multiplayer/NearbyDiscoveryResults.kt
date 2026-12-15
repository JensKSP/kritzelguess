/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.multiplayer

/** A search result belongs to both a Nearby endpoint and an advertised session. Names are display-only. */
internal class NearbyDiscoveryResults {
    private val bySession = mutableMapOf<String, FoundEndpoint>()

    operator fun get(sessionId: String): FoundEndpoint? = bySession[sessionId]

    fun record(endpoint: FoundEndpoint) {
        bySession.entries.removeAll { (id, previous) ->
            id != endpoint.sessionId &&
                (previous.endpointId == endpoint.endpointId || previous.hostId == endpoint.hostId)
        }
        bySession[endpoint.sessionId] = endpoint
    }

    fun lost(endpointId: String) {
        bySession.entries.removeAll { it.value.endpointId == endpointId }
    }

    fun clear(keepSessionId: String? = null) {
        bySession.keys.removeAll { it != keepSessionId }
    }

    fun lobbies(): List<DiscoveredLobby> =
        bySession.values.map { DiscoveredLobby(id = it.sessionId, name = it.name, symbol = it.symbol) }
}
