/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.game.multiplayer

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.IOException

internal enum class MultiplayerPacketType {
    LOBBY,
    READY,
    MATCH,
    PREPARED,
    PING,
    PONG,
    SCHEDULE_ACK,
    RESULT,
    NEXT_READY,
    RETURN_LOBBY,
    REPLAY,
    REPLAY_ACK,
    STATE_REQUEST,
    CHECKPOINT,
    // Appended so older clients can ignore this message without losing the standard lobby settings.
    LOBBY_MISMATCHES,
}

internal data class MultiplayerPacket(
    val type: MultiplayerPacketType,
    val matchId: String = "",
    val round: Int = 0,
    val value: Long = 0,
    val payload: ByteArray = byteArrayOf(),
)

internal data class MultiplayerLobbyConfiguration(
    val settings: MultiplayerSettings,
    val ready: Set<String>,
    val fingerprint: String,
)

/** Application framing stays independent of Nearby and rejects malformed peer data. */
internal object MultiplayerAppWire {
    private const val MAGIC = 0x4B474D50
    private const val MAX_PAYLOAD_BYTES = 30 * 1024
    private const val MAX_PACKET_BYTES = 32 * 1024
    private const val MAX_SETTINGS_BYTES = 128

    fun encode(packet: MultiplayerPacket): ByteArray = write {
        require(packet.matchId.length <= MAX_ID_LENGTH && packet.round >= 0 && packet.payload.size <= MAX_PAYLOAD_BYTES)
        writeInt(MAGIC)
        writeByte(packet.type.ordinal)
        writeUTF(packet.matchId)
        writeInt(packet.round)
        writeLong(packet.value)
        writeInt(packet.payload.size)
        write(packet.payload)
    }
        .also { require(it.size <= MAX_PACKET_BYTES) }

    fun decode(bytes: ByteArray): MultiplayerPacket? =
        read(bytes) {
            require(bytes.size <= MAX_PACKET_BYTES && readInt() == MAGIC)
            val type = MultiplayerPacketType.entries.getOrNull(readUnsignedByte()) ?: error("Invalid packet type")
            val matchId = readUTF().also { require(it.length <= MAX_ID_LENGTH) }
            val round = readInt().also { require(it >= 0) }
            val value = readLong()
            val length = readInt().also { require(it in 0..MAX_PAYLOAD_BYTES && it <= available()) }
            MultiplayerPacket(
                type = type,
                matchId = matchId,
                round = round,
                value = value,
                payload = ByteArray(length).also { readFully(it) },
            )
        }

    fun encodeLobby(configuration: MultiplayerLobbyConfiguration): ByteArray = write {
        require(configuration.fingerprint.length in 1..MAX_ID_LENGTH)
        writeUTF(configuration.fingerprint)
        val settings = MultiplayerGameCodec.encodeSettings(configuration.settings)
        writeInt(settings.size)
        write(settings)
        writePlayerIds(configuration.ready)
    }

    fun lobbyFingerprint(bytes: ByteArray): String? =
        read(bytes) {
            val fingerprint = readUTF().also { require(it.length in 1..MAX_ID_LENGTH) }
            val length = readInt()
            require(length in 1..MAX_SETTINGS_BYTES && length < available())
            require(readUnsignedByte() != MultiplayerGameCodec.VERSION)
            skipBytes(available())
            fingerprint
        }

    fun decodeLobby(bytes: ByteArray): MultiplayerLobbyConfiguration? =
        read(bytes) {
            val fingerprint = readUTF().also { require(it.length in 1..MAX_ID_LENGTH) }
            val length = readInt().also { require(it in 1..MAX_SETTINGS_BYTES && it <= available()) }
            val settings = MultiplayerGameCodec.decodeSettings(ByteArray(length).also { readFully(it) })
            requireNotNull(settings)
            MultiplayerLobbyConfiguration(settings, readPlayerIds(), fingerprint)
        }

    fun encodeMismatches(ids: Set<String>): ByteArray = write { writePlayerIds(ids) }

    fun decodeMismatches(bytes: ByteArray): Set<String>? = read(bytes) { readPlayerIds() }

    fun longBytes(value: Long): ByteArray = write { writeLong(value) }

    fun readLong(bytes: ByteArray): Long? = read(bytes) { readLong() }

    private fun write(block: DataOutputStream.() -> Unit): ByteArray {
        val bytes = ByteArrayOutputStream()
        DataOutputStream(bytes).use { it.block() }
        return bytes.toByteArray()
    }

    @Suppress("SwallowedException") // Invalid input is rejected at the application protocol boundary.
    private fun <T> read(bytes: ByteArray, block: DataInputStream.() -> T): T? {
        if (bytes.size > MAX_PACKET_BYTES) return null
        return try {
            DataInputStream(ByteArrayInputStream(bytes)).use { input ->
                val value = input.block()
                require(input.available() == 0)
                value
            }
        } catch (_: IOException) {
            null
        } catch (_: IllegalArgumentException) {
            null
        } catch (_: IllegalStateException) {
            null
        }
    }
}

private const val MAX_PLAYERS = 4
private const val MAX_ID_LENGTH = 128

private fun DataOutputStream.writePlayerIds(ids: Set<String>) {
    require(ids.size <= MAX_PLAYERS && ids.all { it.isNotBlank() && it.length <= MAX_ID_LENGTH })
    writeByte(ids.size)
    ids.forEach { writeUTF(it) }
}

private fun DataInputStream.readPlayerIds(): Set<String> {
    val count = readUnsignedByte().also { require(it <= MAX_PLAYERS) }
    val ids = List(count) { readUTF().also { id -> require(id.isNotBlank() && id.length <= MAX_ID_LENGTH) } }
    require(ids.distinct().size == ids.size)
    return ids.toSet()
}
