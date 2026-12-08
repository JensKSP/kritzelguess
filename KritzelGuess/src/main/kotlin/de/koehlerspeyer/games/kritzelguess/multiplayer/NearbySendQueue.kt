/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.multiplayer

/** Control and replay each have one independent transfer slot per authenticated endpoint. */
internal class NearbySendQueue {
    enum class OfferResult {
        ACCEPTED,
        DROPPED_REPLAY,
        CONTROL_OVERFLOW,
    }

    data class Transfer(
        val token: Long,
        val endpoint: String,
        val bytes: ByteArray,
        val isReplay: Boolean,
        val startedAtMs: Long,
    )

    data class Snapshot(
        val controlAgeMs: Long,
        val replayAgeMs: Long,
        val controlQueued: Int,
        val replayQueued: Int,
    )

    private data class Queue(
        val control: ArrayDeque<ByteArray> = ArrayDeque(),
        val replay: ArrayDeque<ByteArray> = ArrayDeque(),
    )

    private val queues = mutableMapOf<String, Queue>()
    private val active = mutableMapOf<Long, Transfer>()
    private var nextToken = 0L

    fun offer(endpoint: String, bytes: ByteArray, isReplay: Boolean): OfferResult {
        val queue = queues.getOrPut(endpoint) { Queue() }
        return if (isReplay) {
            if (bytes.size > NearbyLimits.REPLAY_CHUNK_BYTES || queue.replay.size >= NearbyLimits.REPLAY_QUEUE_LENGTH) {
                OfferResult.DROPPED_REPLAY
            } else {
                queue.replay.addLast(bytes)
                OfferResult.ACCEPTED
            }
        } else if (queue.control.size >= NearbyLimits.CONTROL_QUEUE_LENGTH) {
            OfferResult.CONTROL_OVERFLOW
        } else {
            queue.control.addLast(bytes)
            OfferResult.ACCEPTED
        }
    }

    fun take(endpoint: String, nowMs: Long): Transfer? {
        val queue = queues[endpoint] ?: return null
        val transfers = active.values.filter { it.endpoint == endpoint }
        val control = if (transfers.all { it.isReplay }) queue.control.removeFirstOrNull() else null
        val isReplay = control == null
        val bytes = control ?: if (transfers.none { it.isReplay }) queue.replay.removeFirstOrNull() else null
        val transfer = bytes?.let { payloadBytes ->
            Transfer(
                token = ++nextToken,
                endpoint = endpoint,
                bytes = payloadBytes,
                isReplay = isReplay,
                startedAtMs = nowMs,
            )
        }
        if (transfer != null) {
            active[transfer.token] = transfer
        }
        return transfer
    }

    fun snapshot(endpoint: String, nowMs: Long): Snapshot {
        val transfers = active.values.filter { it.endpoint == endpoint }
        val activeControl = transfers.firstOrNull { !it.isReplay }
        val activeReplay = transfers.firstOrNull { it.isReplay }
        val queue = queues[endpoint]
        return Snapshot(
            controlAgeMs = activeControl?.let { nowMs - it.startedAtMs } ?: -1,
            replayAgeMs = activeReplay?.let { nowMs - it.startedAtMs } ?: -1,
            controlQueued = queue?.run { control.size } ?: 0,
            replayQueued = queue?.run { replay.size } ?: 0,
        )
    }

    fun complete(token: Long): String? = active.remove(token)?.endpoint

    fun expiredReplays(nowMs: Long): List<Transfer> {
        val expired =
            active.values.filter {
                it.isReplay && nowMs - it.startedAtMs >= NearbyLimits.REPLAY_TRANSFER_TIMEOUT_MS
            }
        expired.forEach { transfer ->
            active.remove(transfer.token)
            // Other queued chunks may have exhausted their app retries while this transfer stalled.
            // Preserve them; the bounded queue and per-transfer deadline bound their remaining delay.
        }
        return expired
    }

    fun remove(endpoint: String) {
        queues.remove(endpoint)
        active.entries.removeAll { it.value.endpoint == endpoint }
    }

    fun clear() {
        queues.clear()
        active.clear()
    }
}
