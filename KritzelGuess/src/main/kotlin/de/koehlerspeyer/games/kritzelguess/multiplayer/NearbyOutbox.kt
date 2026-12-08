/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.multiplayer

import com.google.android.gms.nearby.connection.Payload
import com.google.android.gms.nearby.connection.PayloadTransferUpdate
import de.koehlerspeyer.games.kritzelguess.R

/** Bounds the radio queue and schedules control before each subsequent replay chunk. */
internal class NearbyOutbox(private val owner: NearbyMultiplayerSession) {
    private data class Queue(
        val control: ArrayDeque<ByteArray> = ArrayDeque(),
        val replay: ArrayDeque<ByteArray> = ArrayDeque(),
    )

    private val queues = mutableMapOf<String, Queue>()
    private val transfers = mutableMapOf<Long, String>()

    fun offer(endpoint: String, bytes: ByteArray, lowPriority: Boolean = false) {
        val queue = queues.getOrPut(endpoint) { Queue() }
        if (lowPriority) {
            if (bytes.size > NearbyLimits.REPLAY_CHUNK_BYTES || queue.replay.size >= NearbyLimits.REPLAY_QUEUE_LENGTH) {
                return
            }
            queue.replay.addLast(bytes)
        } else {
            if (queue.control.size >= NearbyLimits.CONTROL_QUEUE_LENGTH) {
                owner.notice(R.string.mp_connection_failed)
                owner.dropConnection(endpoint)
                remove(endpoint)
                return
            }
            queue.control.addLast(bytes)
        }
        drain(endpoint)
    }

    fun completed(update: PayloadTransferUpdate) {
        if (update.status == PayloadTransferUpdate.Status.IN_PROGRESS) return
        val endpoint = transfers.remove(update.payloadId) ?: return
        if (update.status == PayloadTransferUpdate.Status.SUCCESS) {
            drain(endpoint)
        } else {
            remove(endpoint)
            owner.dropConnection(endpoint)
        }
    }

    fun remove(endpoint: String) {
        queues.remove(endpoint)
        transfers.entries.removeAll { it.value == endpoint }
    }

    fun clear() {
        queues.clear()
        transfers.clear()
    }

    private fun drain(endpoint: String) {
        val queue = queues[endpoint]
        if (endpoint in transfers.values || queue == null) return
        val bytes = queue.control.removeFirstOrNull() ?: queue.replay.removeFirstOrNull() ?: return
        val payload = Payload.fromBytes(bytes)
        transfers[payload.id] = endpoint
        owner.client.sendPayload(endpoint, payload).addOnFailureListener {
            transfers.remove(payload.id)
            remove(endpoint)
            owner.notice(R.string.mp_connection_failed)
            owner.dropConnection(endpoint)
        }
    }
}
