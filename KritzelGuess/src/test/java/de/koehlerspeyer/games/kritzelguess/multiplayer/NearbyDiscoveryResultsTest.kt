/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.multiplayer

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class NearbyDiscoveryResultsTest {
    private val results = NearbyDiscoveryResults()
    private val first = FoundEndpoint(endpointId = "one", sessionId = "a", name = "Player 1", hostId = "host")
    private val other = first.copy(endpointId = "two", sessionId = "b", hostId = "other")

    @Test
    fun keepsIdenticallyNamedLobbies() {
        results.record(first)
        results.record(other)
        assertEquals(listOf("a", "b"), ids())
        results.record(first.copy(sessionId = "new", hostId = "newHost"))
        assertNull(results["a"])
        assertEquals(listOf("b", "new"), ids())
    }

    @Test
    fun lostOldEndpointKeepsNewOne() {
        results.record(first)
        val moved = first.copy(endpointId = "replacement")
        results.record(moved)
        results.lost(first.endpointId)
        assertEquals(moved, results["a"])
        results.record(moved.copy(sessionId = "new", endpointId = "third"))
        assertEquals(listOf("new"), ids())
        results.lost("third")
        assertEquals(emptyList<String>(), ids())
    }

    @Test
    fun onlyKeepHostForReconnect() {
        results.record(first)
        results.record(other)
        results.clear(keepSessionId = first.sessionId)
        assertEquals(first, results["a"])
        assertNull(results["b"])
        results.clear()
        results.record(other.copy(sessionId = "reopened", hostId = "rejoined", endpointId = "new"))
        assertEquals(listOf("reopened"), ids())
    }

    private fun ids() = results.lobbies().map { it.id }
}
