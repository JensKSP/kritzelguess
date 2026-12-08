/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.game.multiplayer

import de.koehlerspeyer.games.kritzelguess.drawing.DrawingReplay
import de.koehlerspeyer.games.kritzelguess.drawing.DrawingReplayLimits

/** One outstanding replay chunk per peer leaves room for time-critical control traffic. */
internal class MultiplayerReplayTransfer(
    private val selfId: () -> String,
    private val send: (String, MultiplayerPacket) -> Unit,
    private val onReplay: (String, DrawingReplay) -> Unit,
) {
    private data class Receiving(
        val size: Int,
        val hash: String,
        val parts: MutableMap<Int, ByteArray> = mutableMapOf(),
    )

    private data class Pending(val outgoingPacket: MultiplayerPacket, val sentAtMs: Long = 0, val retries: Int = 0)

    private val queued = mutableMapOf<String, LinkedHashMap<String, MultiplayerPacket>>()
    private val outstanding = mutableMapOf<String, Pending>()
    private val received = mutableMapOf<String, Receiving>()
    private val completedLogs = mutableMapOf<String, ByteArray>()
    private var knownPeers = emptySet<String>()
    private var latestBytes: ByteArray? = null
    private var previousChunks: List<ByteArray> = emptyList()
    private var hasFinalSnapshot = false
    private var matchId = ""
    private var round = 0
    private var sequence = 0L

    fun reset(id: String, number: Int) {
        matchId = id
        round = number
        queued.clear()
        outstanding.clear()
        received.clear()
        completedLogs.clear()
        knownPeers = emptySet()
        latestBytes = null
        previousChunks = emptyList()
        hasFinalSnapshot = false
    }

    fun offer(bytes: ByteArray, finished: Boolean, peers: List<String>) {
        if (bytes.isEmpty() || bytes.size > DrawingReplayLimits.MAX_BYTES || hasFinalSnapshot) return
        val chunks = MultiplayerReplayWire.split(bytes)
        val hash = if (finished) MultiplayerReplayWire.hash(bytes) else ""
        chunks.forEachIndexed { index, bytesPart ->
            if (previousChunks.getOrNull(index)?.contentEquals(bytesPart) != true || finished && index == 0) {
                val chunk =
                    ReplayTransferChunk(
                        playerId = selfId(),
                        size = bytes.size,
                        index = index,
                        isFinished = finished,
                        hash = hash,
                        bytes = bytesPart,
                    )
                peers.forEach { enqueue(it, chunk) }
            }
        }
        previousChunks = chunks
        hasFinalSnapshot = finished
        latestBytes = bytes.copyOf()
    }

    fun tick(nowMs: Long, peers: List<String>) {
        val connected = peers.toSet()
        (connected - knownPeers).forEach { peer ->
            latestBytes?.let { enqueueSnapshot(peer = peer, id = selfId(), bytes = it, finished = hasFinalSnapshot) }
            completedLogs.forEach { (id, bytes) ->
                if (id != peer) enqueueSnapshot(peer = peer, id = id, bytes = bytes, finished = true)
            }
        }
        knownPeers = connected
        queued.keys.retainAll(connected)
        outstanding.keys.retainAll(connected)
        peers.forEach { tickPeer(it, nowMs) }
    }

    private fun tickPeer(peer: String, nowMs: Long) {
        val pending = outstanding[peer]
        if (pending == null) {
            val queue = queued[peer]
            val entry = queue?.run { entries.firstOrNull() }
            if (entry != null) {
                queue.remove(entry.key)
                outstanding[peer] = Pending(entry.value, nowMs)
                send(peer, entry.value)
            }
        } else if (nowMs - pending.sentAtMs >= RETRY_INTERVAL_MS) {
            if (pending.retries < MAX_RETRIES) {
                outstanding[peer] = pending.copy(sentAtMs = nowMs, retries = pending.retries + 1)
                send(peer, pending.outgoingPacket)
            } else {
                outstanding.remove(peer)
            }
        }
    }

    /** Independent trust checks are guards; nesting them would obscure the protocol boundary. */
    @Suppress("ReturnCount")
    fun receive(
        sender: String,
        packet: MultiplayerPacket,
        allowedIds: Set<String>,
        host: Boolean,
        peers: List<String>,
    ) {
        if (!isCurrentPacket(sender = sender, packet = packet, peers = peers)) return
        if (packet.type == MultiplayerPacketType.REPLAY_ACK) {
            if (outstanding[sender]?.run { outgoingPacket.value } == packet.value) outstanding.remove(sender)
            return
        }
        if (packet.type != MultiplayerPacketType.REPLAY) return
        val chunk = MultiplayerReplayWire.decode(packet.payload) ?: return
        val isUnexpectedSender = host && chunk.playerId != sender
        if (chunk.playerId == selfId() || chunk.playerId !in allowedIds || isUnexpectedSender) return
        send(
            sender,
            MultiplayerPacket(
                type = MultiplayerPacketType.REPLAY_ACK,
                matchId = matchId,
                round = round,
                value = packet.value,
            ),
        )
        if (chunk.playerId in completedLogs) return
        if (host) peers.filter { it != sender }.forEach { enqueue(it, chunk) }
        receiveChunk(chunk)
    }

    private fun isCurrentPacket(sender: String, packet: MultiplayerPacket, peers: List<String>): Boolean =
        packet.matchId == matchId && packet.round == round && sender in peers

    private fun receiveChunk(chunk: ReplayTransferChunk) {
        val staging = recordPart(chunk)
        val bytes = completedBytes(staging) ?: return
        val replay = MultiplayerReplayWire.decodeFinal(bytes) ?: return
        completedLogs[chunk.playerId] = bytes
        received.remove(chunk.playerId)
        onReplay(chunk.playerId, replay)
    }

    private fun recordPart(chunk: ReplayTransferChunk): Receiving {
        val previous = received.getOrPut(chunk.playerId) { Receiving(chunk.size, "") }
        val staging =
            when {
                chunk.isFinished -> previous.copy(size = chunk.size, hash = chunk.hash)
                previous.hash.isEmpty() -> previous.copy(size = maxOf(a = previous.size, b = chunk.size))
                else -> previous
            }
        received[chunk.playerId] = staging
        staging.parts[chunk.index] = chunk.bytes
        return staging
    }

    // Missing data and a mismatched digest are distinct incomplete-state guards.
    @Suppress("ReturnCount")
    private fun completedBytes(staging: Receiving): ByteArray? {
        if (staging.hash.isEmpty()) return null
        val count = (staging.size + MultiplayerReplayWire.CHUNK_BYTES - 1) / MultiplayerReplayWire.CHUNK_BYTES
        val isComplete =
            (0 until count).all { index ->
                staging.parts[index]?.size ==
                    minOf(
                        a = MultiplayerReplayWire.CHUNK_BYTES,
                        b = staging.size - index * MultiplayerReplayWire.CHUNK_BYTES,
                    )
            }
        if (!isComplete) return null
        val bytes = ByteArray(staging.size)
        repeat(count) { index ->
            staging.parts.getValue(index).copyInto(bytes, index * MultiplayerReplayWire.CHUNK_BYTES)
        }
        return bytes.takeIf { MultiplayerReplayWire.hash(it) == staging.hash }
    }

    private fun enqueue(peer: String, chunk: ReplayTransferChunk) {
        val queue = queued.getOrPut(peer) { linkedMapOf() }
        val key = "${chunk.playerId}:${chunk.index}"
        val maxChunks = MAX_PLAYERS * (DrawingReplayLimits.MAX_BYTES / MultiplayerReplayWire.CHUNK_BYTES + 1)
        if (queue.size >= maxChunks && key !in queue) return
        queue[key] =
            MultiplayerPacket(
                type = MultiplayerPacketType.REPLAY,
                matchId = matchId,
                round = round,
                value = ++sequence,
                payload = MultiplayerReplayWire.encode(chunk),
            )
    }

    private fun enqueueSnapshot(peer: String, id: String, bytes: ByteArray, finished: Boolean) {
        val digest = if (finished) MultiplayerReplayWire.hash(bytes) else ""
        MultiplayerReplayWire.split(bytes).forEachIndexed { index, part ->
            enqueue(
                peer,
                ReplayTransferChunk(
                    playerId = id,
                    size = bytes.size,
                    index = index,
                    isFinished = finished,
                    hash = digest,
                    bytes = part,
                ),
            )
        }
    }

    private companion object {
        const val RETRY_INTERVAL_MS = 1_000L
        const val MAX_RETRIES = 3
        const val MAX_PLAYERS = 4
    }
}
