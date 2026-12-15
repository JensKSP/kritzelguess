/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.game.multiplayer

import de.koehlerspeyer.games.kritzelguess.multiplayer.LobbyPlayer
import de.koehlerspeyer.games.kritzelguess.multiplayer.LobbyRole
import de.koehlerspeyer.games.kritzelguess.multiplayer.MultiplayerLobbyState
import java.io.ByteArrayOutputStream
import java.io.DataOutputStream
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MultiplayerAppWireTest {
    @Test
    fun rejectStaleLobbyChecks() {
        val host = LobbyPlayer(id = "host", name = "Ada")
        val source =
            MultiplayerLobbyState(
                selfId = "guest",
                role = LobbyRole.GUEST,
                hostId = host.id,
                players = listOf(host),
            )
        assertTrue(source.copy(nickname = "Ada2").stillReceivingFrom(source))
        assertFalse(MultiplayerLobbyState(source.selfId).stillReceivingFrom(source))
        assertFalse(source.copy(selfId = "rejoined").stillReceivingFrom(source))
        assertFalse(source.copy(role = LobbyRole.HOST).stillReceivingFrom(source))
        assertFalse(source.copy(hostId = "replacement").stillReceivingFrom(source))
        assertFalse(source.copy(players = listOf(host.copy(isConnected = false))).stillReceivingFrom(source))
    }

    @Test
    fun olderLobbyCanShowUpdateNotice() {
        val lobby = MultiplayerLobbyConfiguration(MultiplayerSettings(), emptySet(), "older")
        val bytes = MultiplayerAppWire.encodeLobby(lobby)
        val versionOffset = 2 + lobby.fingerprint.length + Int.SIZE_BYTES
        bytes[versionOffset] = 3
        assertNull(MultiplayerAppWire.decodeLobby(bytes))
        assertEquals("older", MultiplayerAppWire.lobbyFingerprint(bytes))
    }

    @Test
    fun roundTripPacketKinds() {
        MultiplayerPacketType.entries.forEach { type ->
            val packet =
                MultiplayerPacket(
                    type = type,
                    matchId = "match-ä",
                    round = 2,
                    value = 9001,
                    payload = byteArrayOf(0, -1, 127),
                )
            val decoded = requireNotNull(MultiplayerAppWire.decode(MultiplayerAppWire.encode(packet)))
            assertEquals(packet.type, decoded.type)
            assertEquals(packet.matchId, decoded.matchId)
            assertEquals(packet.round, decoded.round)
            assertEquals(packet.value, decoded.value)
            assertArrayEquals(packet.payload, decoded.payload)
        }
    }

    @Test
    fun rejectMalformedFrames() {
        val valid =
            MultiplayerAppWire.encode(
                MultiplayerPacket(type = MultiplayerPacketType.REPLAY, matchId = "match", round = 1),
            )
        assertNull(MultiplayerAppWire.decode(valid.copyOf(4)))
        assertNull(MultiplayerAppWire.decode(valid + byteArrayOf(1)))
        assertNull(MultiplayerAppWire.decode(valid.copyOf().also { it[4] = 127 }))
        assertNull(MultiplayerAppWire.decode(valid.copyOf().also { it[0] = 0 }))
        assertNull(MultiplayerAppWire.decode(ByteArray(32 * 1024 + 1)))
        assertNull(MultiplayerAppWire.readLong(byteArrayOf(1, 2)))
        assertNull(MultiplayerAppWire.readLong(MultiplayerAppWire.longBytes(123) + byteArrayOf(1)))
    }

    @Test
    fun validateReadyIdentities() {
        val configuration =
            MultiplayerLobbyConfiguration(MultiplayerSettings(rounds = 12), setOf("host", "guest"), "sha256")
        val decoded = MultiplayerAppWire.decodeLobby(MultiplayerAppWire.encodeLobby(configuration))
        assertEquals(configuration, decoded)
        assertNull(MultiplayerAppWire.decodeLobby(lobbyBytes(listOf("guest", "guest"))))
        assertNull(MultiplayerAppWire.decodeLobby(lobbyBytes(listOf(""))))
        assertNull(MultiplayerAppWire.decodeLobby(lobbyBytes(List(5) { "guest-$it" })))
    }

    @Test
    fun validateMismatchIdentities() {
        val ids = setOf("guest1", "guest2")
        val bytes = MultiplayerAppWire.encodeMismatches(ids)
        assertEquals(ids, MultiplayerAppWire.decodeMismatches(bytes))
        assertNull(MultiplayerAppWire.decodeMismatches(bytes + byteArrayOf(0)))
        assertNull(MultiplayerAppWire.decodeMismatches(bytes.copyOf(bytes.size - 1)))
        assertNull(MultiplayerAppWire.decodeMismatches(byteArrayOf(5)))
        assertNull(MultiplayerAppWire.decodeMismatches(byteArrayOf(1, 0, 0)))
    }

    @Test
    fun validateOutboundLobby() {
        val invalid = MultiplayerLobbyConfiguration(MultiplayerSettings(), setOf(""), "sha256")
        var isRejected = false
        try {
            MultiplayerAppWire.encodeLobby(invalid)
        } catch (_: IllegalArgumentException) {
            isRejected = true
        }
        assertTrue(isRejected)
    }

    private fun lobbyBytes(ids: List<String>): ByteArray {
        val bytes = ByteArrayOutputStream()
        DataOutputStream(bytes).use { output ->
            output.writeUTF("sha256")
            val settings = MultiplayerGameCodec.encodeSettings(MultiplayerSettings())
            output.writeInt(settings.size)
            output.write(settings)
            output.writeByte(ids.size)
            ids.forEach { id -> output.writeUTF(id) }
        }
        return bytes.toByteArray()
    }
}
