/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.multiplayer

import java.util.UUID
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LobbyWireTest {
    private val session = UUID.randomUUID().toString()
    private val player = UUID.randomUUID().toString()
    private val target = UUID.randomUUID().toString()

    @Test
    fun requestCarriesReconnectIntent() {
        val encoded =
            LobbyWire.request(
                EndpointIdentity(
                    sessionId = session,
                    name = "Drawing tablet",
                    playerId = player,
                    targetSessionId = target,
                    isReconnect = true,
                ),
            )
        val decoded = requireNotNull(LobbyWire.endpoint(encoded))
        assertEquals(session, decoded.sessionId)
        assertEquals(player, decoded.playerId)
        assertEquals(target, decoded.targetSessionId)
        assertTrue(decoded.isReconnect)
        assertEquals("Drawing tablet", decoded.name)
        assertTrue(encoded.size <= 128)
    }

    @Test
    fun unicodeAdvertisementBudget() {
        val encoded =
            LobbyWire.advertisement(EndpointIdentity(sessionId = session, name = "猫".repeat(32), playerId = player))
        assertTrue(encoded.size <= 128)
        val name = requireNotNull(LobbyWire.endpoint(encoded)).name
        assertTrue(name.toByteArray(Charsets.UTF_8).size <= 64)
        assertFalse(name.contains('\uFFFD'))
    }

    @Test
    fun rejectMalformedAdvertisements() {
        val encoded = LobbyWire.advertisement(EndpointIdentity(sessionId = session, name = "Tablet", playerId = player))
        assertNull(LobbyWire.endpoint(encoded.copyOf(8)))
        assertNull(LobbyWire.endpoint(encoded + byteArrayOf(1)))
        assertNull(LobbyWire.endpoint(encoded.also { it[0] = 77 }))
    }

    @Test
    fun bindProofToConnection() {
        val secret = LobbyWire.secret()
        val nonce = LobbyWire.secret()
        val token = LobbyWire.secret()
        fun proofFor(
            selectedNonce: ByteArray = nonce,
            selectedToken: ByteArray = token,
            selectedSession: String = session,
            selectedPlayer: String = player,
        ) =
            LobbyWire.proof(
                secret = secret,
                nonce = selectedNonce,
                token = selectedToken,
                sessionId = selectedSession,
                playerId = selectedPlayer,
            )
        val proof = proofFor()
        assertTrue(LobbyWire.sameProof(first = proof, second = proofFor()))
        val mismatches =
            listOf(
                proofFor(selectedNonce = LobbyWire.secret()),
                proofFor(selectedToken = LobbyWire.secret()),
                proofFor(selectedSession = target),
                proofFor(selectedPlayer = target),
            )
        mismatches.forEach { assertFalse(LobbyWire.sameProof(first = proof, second = it)) }
    }

    @Test
    fun opaqueApplicationRoundTrip() {
        val body = ByteArray(LobbyWire.MAX_APPLICATION_BYTES) { (it % 255).toByte() }
        val encoded = LobbyWire.packet(LobbyWire.APPLICATION) { with(LobbyWire) { blob(body) } }
        assertTrue(encoded.size <= 32_768)
        assertTrue(
            LobbyWire.parse(encoded) { kind, input ->
                assertEquals(LobbyWire.APPLICATION, kind)
                assertArrayEquals(body, with(LobbyWire) { input.blob() })
            },
        )
    }

    @Test
    fun rejectOversizedBlobs() {
        val encoded = LobbyWire.packet(LobbyWire.APPLICATION) { writeInt(Int.MAX_VALUE) }
        assertFalse(LobbyWire.parse(encoded) { _, input -> with(LobbyWire) { input.blob() } })
        assertFalse(LobbyWire.parse(ByteArray(32_769)) { _, _ -> error("Must not decode") })
    }

    @Test
    fun rejectDuplicatePlayerIds() {
        val encoded =
            LobbyWire.packet(LobbyWire.ROSTER) {
                writeByte(2)
                repeat(2) {
                    with(LobbyWire) { uuid(player) }
                    writeUTF("Player")
                    writeBoolean(true)
                }
            }
        assertFalse(LobbyWire.parse(encoded) { _, input -> with(LobbyWire) { input.players() } })
    }

    @Test
    fun emojiAdvertisementFitsBudget() {
        val name = "😀".repeat(16)
        val identity = EndpointIdentity(sessionId = session, name = name, playerId = player)
        val encoded = LobbyWire.advertisement(identity)
        assertTrue(encoded.size <= 128)
        assertEquals(name, requireNotNull(LobbyWire.endpoint(encoded)).name)
    }

    @Test
    fun preserveUnicodeNames() {
        assertEquals("猫猫", LobbyWire.safeName(value = "猫猫猫", maxBytes = 8, maxCharacters = 32))
        assertEquals("e\u0301", LobbyWire.safeName(value = "e\u0301x", maxBytes = 3, maxCharacters = 1))
        val name = LobbyWire.safeName(value = "😀😀", maxBytes = 5, maxCharacters = 32)
        assertEquals("😀", name)
        assertNotEquals("", name)
    }
}
