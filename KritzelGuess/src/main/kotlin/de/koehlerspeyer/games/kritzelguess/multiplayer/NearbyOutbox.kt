/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.multiplayer

import com.google.android.gms.nearby.connection.Payload
import com.google.android.gms.nearby.connection.PayloadTransferUpdate
import de.koehlerspeyer.games.kritzelguess.R

/**
 * Advance control after SDK acceptance, retaining bounded delivery tracking until its terminal callback. All frames are
 * BYTES, whose receive order is guaranteed by Nearby:
 * https://developers.google.com/nearby/connections/android/exchange-data#ordering_with_multiple_payloads
 */
internal class NearbyOutbox(private val owner: NearbyMultiplayerSession) {
    private val queue = NearbySendQueue()
    private val transfers = mutableMapOf<Long, NearbySendQueue.Transfer>()

    fun offer(endpoint: String, bytes: ByteArray, lowPriority: Boolean = false) {
        when (queue.offer(endpoint = endpoint, bytes = bytes, isReplay = lowPriority)) {
            NearbySendQueue.OfferResult.ACCEPTED -> {
                drain(endpoint)
            }
            NearbySendQueue.OfferResult.DROPPED_REPLAY -> {
                return
            }
            NearbySendQueue.OfferResult.CONTROL_OVERFLOW -> {
                owner.notice(R.string.mp_connection_failed)
                owner.dropConnection(endpoint = endpoint, cause = NearbyDropCause.QUEUE_FULL)
                remove(endpoint)
            }
        }
    }

    fun completed(update: PayloadTransferUpdate) {
        if (update.status == PayloadTransferUpdate.Status.IN_PROGRESS) return
        val transfer = transfers.remove(update.payloadId) ?: return
        owner.diagnostics.terminal(
            transfer = transfer,
            status = update.status,
            isSuccess = update.status == PayloadTransferUpdate.Status.SUCCESS,
        )
        if (update.status == PayloadTransferUpdate.Status.SUCCESS) {
            queue.complete(transfer.token)?.let(::drain)
        } else {
            remove(transfer.endpoint)
            owner.dropConnection(endpoint = transfer.endpoint, cause = NearbyDropCause.TRANSFER_FAILURE)
        }
    }

    fun tick(nowMs: Long) {
        queue.expiredReplays(nowMs).forEach { expired ->
            owner.diagnostics.replayExpired(expired)
            val payloadId = transfers.entries.firstOrNull { it.value.token == expired.token }?.key
            if (payloadId != null) {
                transfers.remove(payloadId)
                owner.client.cancelPayload(payloadId)
            }
            drain(expired.endpoint)
        }
    }

    fun snapshot(endpoint: String, nowMs: Long): NearbySendQueue.Snapshot =
        queue.snapshot(endpoint = endpoint, nowMs = nowMs)

    fun remove(endpoint: String) {
        queue.remove(endpoint)
        transfers.entries.removeAll { it.value.endpoint == endpoint }
    }

    fun clearReplays() {
        queue.clearReplays()
        val payloadIds = transfers.filterValues { it.isReplay }.keys.toList()
        // Remove all tracking before cancellation can produce a late SDK callback.
        payloadIds.forEach { transfers.remove(it) }
        payloadIds.forEach { owner.client.cancelPayload(it) }
    }

    fun clear() {
        queue.clear()
        transfers.clear()
    }

    private fun drain(endpoint: String) {
        var transfer = queue.take(endpoint = endpoint, nowMs = owner.now())
        while (transfer != null) {
            send(transfer)
            transfer = queue.take(endpoint = endpoint, nowMs = owner.now())
        }
    }

    private fun send(transfer: NearbySendQueue.Transfer) {
        val payload = Payload.fromBytes(transfer.bytes)
        transfers[payload.id] = transfer
        owner.client
            .sendPayload(transfer.endpoint, payload)
            .addOnSuccessListener {
                // Acceptance is not delivery; keep tracking terminal failures and the pending-credit bound.
                if (transfers[payload.id]?.token == transfer.token) {
                    queue.sdkAccepted(transfer.token)?.let(::drain)
                }
            }
            .addOnFailureListener { failure ->
                // A callback from a removed connection cannot tear down its replacement.
                if (transfers.remove(payload.id) != null) {
                    owner.diagnostics.taskFailure(endpoint = transfer.endpoint, failure = failure)
                    remove(transfer.endpoint)
                    owner.notice(R.string.mp_connection_failed)
                    owner.dropConnection(endpoint = transfer.endpoint, cause = NearbyDropCause.SEND_TASK)
                }
            }
    }
}
