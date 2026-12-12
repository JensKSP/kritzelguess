/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.multiplayer

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.security.MessageDigest
import java.security.SecureRandom
import java.text.BreakIterator
import java.util.UUID
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

internal data class EndpointIdentity(
    val sessionId: String,
    val name: String,
    val playerId: String = "",
    val targetSessionId: String = "",
    val isReconnect: Boolean = false,
    val symbol: PlayerSymbol = PlayerSymbol.HAT,
)

@Suppress("TooManyFunctions") // One bounded wire format shares its framing, typed fields and authentication primitives.
internal object LobbyWire {
    const val VERSION = 4
    const val MAX_APPLICATION_BYTES = 32_000
    const val WELCOME = 1
    const val ROSTER = 2
    const val APPLICATION = 3
    const val NAME = 4
    const val HEARTBEAT = 5
    const val REMOVE = 6
    const val CLOSE = 7
    const val LEAVE = 8
    const val ACK = 9
    const val CHALLENGE = 10
    const val PROOF = 11
    private const val MAGIC = 0x4B474C31
    private const val AUTH_ALGORITHM = "HmacSHA256"
    private const val SECRET_SIZE = 32
    private val random = SecureRandom()

    fun advertisement(identity: EndpointIdentity): ByteArray = endpointBytes {
        writeByte(0)
        uuid(identity.sessionId)
        uuid(identity.playerId.ifEmpty { identity.sessionId })
        writeByte(identity.symbol.ordinal)
        endpointName(value = identity.name, maxCharacters = NearbyLimits.LOBBY_CHARACTERS)
    }

    fun request(identity: EndpointIdentity): ByteArray = endpointBytes {
        writeByte(1)
        uuid(identity.sessionId)
        uuid(identity.playerId)
        uuid(identity.targetSessionId)
        writeBoolean(identity.isReconnect)
        writeByte(identity.symbol.ordinal)
        endpointName(value = identity.name, maxCharacters = NearbyLimits.NICKNAME_CHARACTERS)
    }

    fun endpoint(bytes: ByteArray): EndpointIdentity? = runCatching {
        require(bytes.size in NearbyLimits.MIN_ENDPOINT_BYTES..NearbyLimits.MAX_ENDPOINT_BYTES)
        DataInputStream(ByteArrayInputStream(bytes)).use { input ->
            require(input.readUnsignedByte() == VERSION)
            val kind = input.readUnsignedByte()
            require(kind in 0..1)
            val sessionId = input.uuid()
            val result =
                if (kind == 0) {
                    val playerId = input.uuid()
                    val symbol = input.symbol()
                    val name = input.endpointName()
                    EndpointIdentity(sessionId = sessionId, name = name, playerId = playerId, symbol = symbol)
                } else {
                    val playerId = input.uuid()
                    val target = input.uuid()
                    val isReconnect = input.readBoolean()
                    val symbol = input.symbol()
                    EndpointIdentity(
                        sessionId = sessionId,
                        name = input.endpointName(),
                        playerId = playerId,
                        targetSessionId = target,
                        isReconnect = isReconnect,
                        symbol = symbol,
                    )
                }
            require(input.available() == 0 && result.name.isNotBlank())
            require(
                safeName(
                    value = result.name,
                    maxBytes = NearbyLimits.NAME_BYTES,
                    maxCharacters = NearbyLimits.LOBBY_CHARACTERS,
                ) == result.name,
            )
            result
        }
    }
        .getOrNull()

    fun packet(type: Int, body: DataOutputStream.() -> Unit = {}): ByteArray {
        val output = ByteArrayOutputStream()
        DataOutputStream(output).use { stream ->
            stream.writeInt(MAGIC)
            stream.writeByte(type)
            stream.body()
        }
        return output.toByteArray().also { require(it.size <= NearbyLimits.MAX_PAYLOAD_BYTES) }
    }

    fun parse(bytes: ByteArray, action: (Int, DataInputStream) -> Unit): Boolean = runCatching {
        require(bytes.size in NearbyLimits.FRAME_HEADER_BYTES..NearbyLimits.MAX_PAYLOAD_BYTES)
        DataInputStream(ByteArrayInputStream(bytes)).use { input ->
            require(input.readInt() == MAGIC)
            action(input.readUnsignedByte(), input)
            require(input.available() == 0)
        }
    }
        .isSuccess

    fun DataOutputStream.players(players: List<LobbyPlayer>) {
        require(players.size in 1..NearbyLimits.MAX_PLAYERS)
        writeByte(players.size)
        players.forEach { player ->
            uuid(player.id)
            writeUTF(
                safeName(
                    value = player.name,
                    maxBytes = NearbyLimits.NAME_BYTES,
                    maxCharacters = NearbyLimits.NICKNAME_CHARACTERS,
                ),
            )
            writeBoolean(player.isConnected)
            writeByte(player.symbol.ordinal)
        }
    }

    fun DataInputStream.players(): List<LobbyPlayer> {
        val count = readUnsignedByte()
        require(count in 1..NearbyLimits.MAX_PLAYERS)
        val players =
            List(count) {
                val id = uuid()
                val name = readUTF()
                require(
                    name.isNotBlank() &&
                        safeName(
                            value = name,
                            maxBytes = NearbyLimits.NAME_BYTES,
                            maxCharacters = NearbyLimits.NICKNAME_CHARACTERS,
                        ) == name,
                )
                LobbyPlayer(id = id, name = name, isConnected = readBoolean(), symbol = symbol())
            }
        require(players.map(LobbyPlayer::id).distinct().size == count)
        require(players.map(LobbyPlayer::symbol).distinct().size == count)
        return players
    }

    fun DataOutputStream.blob(bytes: ByteArray) {
        require(bytes.size <= MAX_APPLICATION_BYTES)
        writeInt(bytes.size)
        write(bytes)
    }

    fun DataInputStream.blob(maximum: Int = MAX_APPLICATION_BYTES): ByteArray {
        val size = readInt()
        require(size in 0..maximum && size <= available())
        return ByteArray(size).also { readFully(it) }
    }

    fun secret(): ByteArray = ByteArray(SECRET_SIZE).also(random::nextBytes)

    fun proof(secret: ByteArray, nonce: ByteArray, token: ByteArray, sessionId: String, playerId: String): ByteArray {
        val mac = Mac.getInstance(AUTH_ALGORITHM)
        mac.init(SecretKeySpec(secret, AUTH_ALGORITHM))
        mac.update(nonce)
        mac.update(token)
        mac.update(sessionId.toByteArray(Charsets.UTF_8))
        return mac.doFinal(playerId.toByteArray(Charsets.UTF_8))
    }

    fun sameProof(first: ByteArray, second: ByteArray): Boolean = MessageDigest.isEqual(first, second)

    fun safeName(value: String, maxBytes: Int, maxCharacters: Int): String =
        cutName(value.trim().filterNot(Char::isISOControl), maxBytes, maxCharacters)

    /**
     * The longest start of [clean] within both limits that ends between whole characters. The byte limit matters too:
     * one character can carry any number of accents.
     */
    fun cutName(clean: String, maxBytes: Int, maxCharacters: Int): String {
        val iterator = BreakIterator.getCharacterInstance().apply { setText(clean) }
        var end = iterator.first()
        var count = 0
        while (count < maxCharacters) {
            val next = iterator.next()
            if (
                next == BreakIterator.DONE ||
                    clean.substring(startIndex = 0, endIndex = next).toByteArray(Charsets.UTF_8).size > maxBytes
            ) {
                break
            }
            end = next
            count++
        }
        return clean.substring(startIndex = 0, endIndex = end)
    }

    fun DataOutputStream.uuid(value: String) {
        val id = UUID.fromString(value)
        writeLong(id.mostSignificantBits)
        writeLong(id.leastSignificantBits)
    }

    fun DataInputStream.uuid(): String = UUID(readLong(), readLong()).toString()

    fun DataInputStream.symbol(): PlayerSymbol {
        val index = readUnsignedByte()
        require(index < PlayerSymbol.entries.size)
        return PlayerSymbol.fromWire(index)
    }

    private fun DataOutputStream.endpointName(value: String, maxCharacters: Int) {
        val name = safeName(value = value, maxBytes = NearbyLimits.NAME_BYTES, maxCharacters = maxCharacters)
        val bytes = name.toByteArray(Charsets.UTF_8)
        writeByte(bytes.size)
        write(bytes)
    }

    private fun DataInputStream.endpointName(): String {
        val size = readUnsignedByte()
        require(size <= NearbyLimits.NAME_BYTES && size <= available())
        val bytes = ByteArray(size).also { readFully(it) }
        val name = bytes.toString(Charsets.UTF_8)
        require(name.toByteArray(Charsets.UTF_8).contentEquals(bytes))
        return name
    }

    private fun endpointBytes(body: DataOutputStream.() -> Unit): ByteArray {
        val output = ByteArrayOutputStream()
        DataOutputStream(output).use { stream ->
            stream.writeByte(VERSION)
            stream.body()
        }
        return output.toByteArray().also { require(it.size <= NearbyLimits.MAX_ENDPOINT_BYTES) }
    }
}
