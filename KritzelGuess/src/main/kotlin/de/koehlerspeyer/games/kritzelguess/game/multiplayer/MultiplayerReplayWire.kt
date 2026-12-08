/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.game.multiplayer

import de.koehlerspeyer.games.kritzelguess.drawing.DrawingReplay
import de.koehlerspeyer.games.kritzelguess.drawing.DrawingReplayCodec
import de.koehlerspeyer.games.kritzelguess.drawing.DrawingReplayEventType
import de.koehlerspeyer.games.kritzelguess.drawing.DrawingReplayLimits
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.IOException
import java.security.MessageDigest

internal data class ReplayTransferChunk(
    val playerId: String,
    val size: Int,
    val index: Int,
    val isFinished: Boolean,
    val hash: String,
    val bytes: ByteArray,
)

/** Transfer framing leaves space for application and session headers below the radio's limit. */
internal object MultiplayerReplayWire {
    const val CHUNK_BYTES = 6 * 1024
    private const val MAX_METADATA_BYTES = 512
    private const val MAX_ID_LENGTH = 128
    private const val HASH_LENGTH = 64

    fun encode(chunk: ReplayTransferChunk): ByteArray {
        val bytes = ByteArrayOutputStream()
        DataOutputStream(bytes).use { output ->
            output.writeUTF(chunk.playerId)
            output.writeInt(chunk.size)
            output.writeInt(chunk.index)
            output.writeBoolean(chunk.isFinished)
            output.writeUTF(chunk.hash)
            output.writeInt(chunk.bytes.size)
            output.write(chunk.bytes)
        }
        return bytes.toByteArray()
    }

    @Suppress("SwallowedException") // Invalid peer chunks cannot escape into the session loop.
    fun decode(bytes: ByteArray): ReplayTransferChunk? =
        try {
            require(bytes.size <= CHUNK_BYTES + MAX_METADATA_BYTES)
            DataInputStream(ByteArrayInputStream(bytes)).use { input ->
                val id = input.readUTF().also { id -> require(id.length in 1..MAX_ID_LENGTH) }
                val size = input.readInt().also { size -> require(size in 1..DrawingReplayLimits.MAX_BYTES) }
                val index = input.readInt().also { index -> require(index in 0..(size - 1) / CHUNK_BYTES) }
                val isFinished = input.readBoolean()
                val hash = input.readUTF().also { value -> require(validHash(value, isFinished)) }
                val length =
                    input.readInt().also { value ->
                        require(value == minOf(a = CHUNK_BYTES, b = size - index * CHUNK_BYTES))
                        require(value == input.available())
                    }
                val part = ByteArray(length).apply { input.readFully(this) }
                ReplayTransferChunk(
                    playerId = id,
                    size = size,
                    index = index,
                    isFinished = isFinished,
                    hash = hash,
                    bytes = part,
                )
            }
        } catch (_: IOException) {
            null
        } catch (_: IllegalArgumentException) {
            null
        }

    private fun validHash(value: String, isFinished: Boolean): Boolean =
        if (isFinished) {
            value.length == HASH_LENGTH && value.all { it in '0'..'9' || it in 'a'..'f' }
        } else {
            value.isEmpty()
        }

    @Suppress("SwallowedException") // Incomplete or invalid logs show an unavailable card instead.
    fun decodeFinal(bytes: ByteArray): DrawingReplay? =
        try {
            DrawingReplayCodec.decode(bytes).takeIf {
                it.isIncomplete || it.events.lastOrNull()?.type == DrawingReplayEventType.LOCK
            }
        } catch (_: IOException) {
            null
        } catch (_: IllegalArgumentException) {
            null
        }

    fun split(bytes: ByteArray): List<ByteArray> =
        (bytes.indices step CHUNK_BYTES).map { offset ->
            bytes.copyOfRange(fromIndex = offset, toIndex = minOf(a = offset + CHUNK_BYTES, b = bytes.size))
        }

    fun hash(bytes: ByteArray): String =
        MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }
}
