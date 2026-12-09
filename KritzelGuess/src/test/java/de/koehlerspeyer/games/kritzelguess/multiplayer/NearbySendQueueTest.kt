/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.multiplayer

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Test

class NearbySendQueueTest {
    @Test
    fun controlBypassesStalledReplay() {
        val queue = NearbySendQueue()
        val replay = byteArrayOf(1)
        val pause = byteArrayOf(2)
        val heartbeat = byteArrayOf(3)
        queue.offer(endpoint = LIVE, bytes = replay, isReplay = true)
        val stalled = checkNotNull(queue.take(endpoint = LIVE, nowMs = 0))
        queue.offer(endpoint = LIVE, bytes = pause, isReplay = false)
        queue.offer(endpoint = LIVE, bytes = heartbeat, isReplay = false)
        val control = checkNotNull(queue.take(endpoint = LIVE, nowMs = 0))
        assertArrayEquals(pause, control.bytes)
        assertNotEquals(stalled.token, control.token)
        assertNull(queue.take(endpoint = LIVE, nowMs = 0))
        assertEquals(LIVE, queue.complete(control.token))
        assertArrayEquals(heartbeat, checkNotNull(queue.take(endpoint = LIVE, nowMs = 0)).bytes)
        // Both control frames progress without completing the replay transfer.
        assertEquals(LIVE, queue.complete(stalled.token))
    }

    @Test
    fun lostPeersDoNotBlockLivePeer() {
        val queue = NearbySendQueue()
        listOf("lost-first", "lost-second", LIVE).forEach { endpoint ->
            queue.offer(endpoint = endpoint, bytes = byteArrayOf(1), isReplay = true)
            queue.take(endpoint = endpoint, nowMs = 0)
            queue.offer(endpoint = endpoint, bytes = byteArrayOf(2), isReplay = false)
        }
        val live = checkNotNull(queue.take(endpoint = LIVE, nowMs = 0))
        assertArrayEquals(byteArrayOf(2), live.bytes)
        queue.remove("lost-first")
        queue.remove("lost-second")
        assertEquals(LIVE, queue.complete(live.token))
        queue.offer(endpoint = LIVE, bytes = byteArrayOf(3), isReplay = false)
        assertArrayEquals(byteArrayOf(3), checkNotNull(queue.take(endpoint = LIVE, nowMs = 0)).bytes)
    }

    @Test
    fun eachLaneRetainsOrderAndBounds() {
        val queue = NearbySendQueue()
        repeat(NearbyLimits.CONTROL_QUEUE_LENGTH) { index ->
            assertEquals(
                NearbySendQueue.OfferResult.ACCEPTED,
                queue.offer(endpoint = LIVE, bytes = byteArrayOf(index.toByte()), isReplay = false),
            )
        }
        assertEquals(
            NearbySendQueue.OfferResult.CONTROL_OVERFLOW,
            queue.offer(endpoint = LIVE, bytes = byteArrayOf(0), isReplay = false),
        )
        repeat(NearbyLimits.REPLAY_QUEUE_LENGTH) { index ->
            assertEquals(
                NearbySendQueue.OfferResult.ACCEPTED,
                queue.offer(endpoint = LIVE, bytes = byteArrayOf(index.toByte()), isReplay = true),
            )
        }
        assertEquals(
            NearbySendQueue.OfferResult.DROPPED_REPLAY,
            queue.offer(endpoint = LIVE, bytes = byteArrayOf(0), isReplay = true),
        )
        repeat(NearbyLimits.CONTROL_QUEUE_LENGTH) { index ->
            val control = checkNotNull(queue.take(endpoint = LIVE, nowMs = 0))
            assertArrayEquals(byteArrayOf(index.toByte()), control.bytes)
            queue.complete(control.token)
        }
        repeat(NearbyLimits.REPLAY_QUEUE_LENGTH) { index ->
            val replay = checkNotNull(queue.take(endpoint = LIVE, nowMs = 0))
            assertArrayEquals(byteArrayOf(index.toByte()), replay.bytes)
            queue.complete(replay.token)
        }
        assertNull(queue.take(endpoint = LIVE, nowMs = 0))
    }

    @Test
    fun staleCompletionKeepsNewLink() {
        val queue = NearbySendQueue()
        queue.offer(endpoint = LIVE, bytes = byteArrayOf(1), isReplay = true)
        val stale = checkNotNull(queue.take(endpoint = LIVE, nowMs = 0))
        queue.remove(LIVE)
        queue.offer(endpoint = LIVE, bytes = byteArrayOf(2), isReplay = true)
        val fresh = checkNotNull(queue.take(endpoint = LIVE, nowMs = 0))
        assertNull(queue.complete(stale.token))
        assertNull(queue.take(endpoint = LIVE, nowMs = 0))
        assertEquals(LIVE, queue.complete(fresh.token))
    }

    @Test
    fun oversizedReplayIsDropped() {
        val queue = NearbySendQueue()
        assertEquals(
            NearbySendQueue.OfferResult.DROPPED_REPLAY,
            queue.offer(endpoint = LIVE, bytes = ByteArray(NearbyLimits.REPLAY_CHUNK_BYTES + 1), isReplay = true),
        )
        assertNull(queue.take(endpoint = LIVE, nowMs = 0))
    }

    @Test
    fun expiryPreservesQueuedChunk() {
        val queue = NearbySendQueue()
        queue.offer(endpoint = LIVE, bytes = byteArrayOf(1), isReplay = true)
        val stalled = checkNotNull(queue.take(endpoint = LIVE, nowMs = 0))
        queue.offer(endpoint = LIVE, bytes = byteArrayOf(2), isReplay = true)
        queue.offer(endpoint = LIVE, bytes = byteArrayOf(3), isReplay = false)
        val control = checkNotNull(queue.take(endpoint = LIVE, nowMs = 0))
        assertEquals(emptyList<NearbySendQueue.Transfer>(), queue.expiredReplays(TIMEOUT_MS - 1))
        assertEquals(listOf(stalled), queue.expiredReplays(TIMEOUT_MS))
        assertNull(queue.complete(stalled.token))
        // The next chunk may have exhausted its app retries behind the stalled SDK transfer.
        val queuedChunk = checkNotNull(queue.take(endpoint = LIVE, nowMs = TIMEOUT_MS))
        assertArrayEquals(byteArrayOf(2), queuedChunk.bytes)
        assertNull(queue.take(endpoint = LIVE, nowMs = TIMEOUT_MS))
        assertEquals(LIVE, queue.complete(control.token))
        assertEquals(LIVE, queue.complete(queuedChunk.token))
        queue.offer(endpoint = LIVE, bytes = byteArrayOf(4), isReplay = true)
        val nextRound = checkNotNull(queue.take(endpoint = LIVE, nowMs = TIMEOUT_MS))
        assertArrayEquals(byteArrayOf(4), nextRound.bytes)
        assertEquals(LIVE, queue.complete(nextRound.token))
    }

    @Test
    fun acceptedControlPreservesFifo() {
        val queue = NearbySendQueue()
        listOf(1, 2, 3).forEach { value ->
            queue.offer(endpoint = LIVE, bytes = byteArrayOf(value.toByte()), isReplay = false)
        }
        val first = checkNotNull(queue.take(endpoint = LIVE, nowMs = 0))
        assertArrayEquals(byteArrayOf(1), first.bytes)
        assertNull(queue.take(endpoint = LIVE, nowMs = 0))
        assertEquals(LIVE, queue.sdkAccepted(first.token))
        val second = checkNotNull(queue.take(endpoint = LIVE, nowMs = 1))
        assertArrayEquals(byteArrayOf(2), second.bytes)
        assertEquals(LIVE, queue.sdkAccepted(second.token))
        val third = checkNotNull(queue.take(endpoint = LIVE, nowMs = 2))
        assertArrayEquals(byteArrayOf(3), third.bytes)
        // Missing terminal callbacks for both earlier frames must not withhold the heartbeat.
        val snapshot = queue.snapshot(endpoint = LIVE, nowMs = 3)
        assertEquals(2, snapshot.controlAccepted)
        assertEquals(1L, snapshot.controlApiAgeMs)
        // Acceptance retained the earlier delivery record for its later terminal success/failure.
        assertEquals(LIVE, queue.complete(first.token))
    }

    @Test
    fun pendingControlCreditIsBounded() {
        val queue = NearbySendQueue()
        val tokens = mutableListOf<Long>()
        repeat(NearbyLimits.CONTROL_PENDING_LENGTH) { index ->
            queue.offer(endpoint = LIVE, bytes = byteArrayOf(index.toByte()), isReplay = false)
            val transfer = checkNotNull(queue.take(endpoint = LIVE, nowMs = 0))
            tokens += transfer.token
            queue.sdkAccepted(transfer.token)
        }
        queue.offer(endpoint = LIVE, bytes = byteArrayOf(NEXT_ROUND), isReplay = false)
        assertNull(queue.take(endpoint = LIVE, nowMs = 0))
        assertEquals(NearbyLimits.CONTROL_PENDING_LENGTH, queue.snapshot(endpoint = LIVE, nowMs = 0).controlAccepted)
        assertEquals(LIVE, queue.complete(tokens.first()))
        val next = checkNotNull(queue.take(endpoint = LIVE, nowMs = 0))
        assertArrayEquals(byteArrayOf(NEXT_ROUND), next.bytes)
        // A duplicate old completion cannot release additional pending credit.
        assertNull(queue.complete(tokens.first()))
        queue.sdkAccepted(next.token)
        assertEquals(NearbyLimits.CONTROL_PENDING_LENGTH, queue.snapshot(endpoint = LIVE, nowMs = 0).controlAccepted)
    }

    @Test
    fun staleAcceptanceKeepsNewLink() {
        val queue = NearbySendQueue()
        queue.offer(endpoint = LIVE, bytes = byteArrayOf(1), isReplay = false)
        val stale = checkNotNull(queue.take(endpoint = LIVE, nowMs = 0))
        queue.remove(LIVE)
        queue.offer(endpoint = LIVE, bytes = byteArrayOf(2), isReplay = false)
        queue.offer(endpoint = LIVE, bytes = byteArrayOf(3), isReplay = false)
        val fresh = checkNotNull(queue.take(endpoint = LIVE, nowMs = 0))
        assertNull(queue.sdkAccepted(stale.token))
        assertNull(queue.complete(stale.token))
        assertNull(queue.take(endpoint = LIVE, nowMs = 0))
        queue.sdkAccepted(fresh.token)
        assertArrayEquals(byteArrayOf(3), checkNotNull(queue.take(endpoint = LIVE, nowMs = 0)).bytes)
    }

    @Test
    fun completionCanPrecedeAcceptance() {
        val queue = NearbySendQueue()
        queue.offer(endpoint = LIVE, bytes = byteArrayOf(1), isReplay = false)
        queue.offer(endpoint = LIVE, bytes = byteArrayOf(2), isReplay = false)
        val first = checkNotNull(queue.take(endpoint = LIVE, nowMs = 0))
        assertEquals(LIVE, queue.complete(first.token))
        val second = checkNotNull(queue.take(endpoint = LIVE, nowMs = 0))
        assertNull(queue.sdkAccepted(first.token))
        assertNull(queue.take(endpoint = LIVE, nowMs = 0))
        assertEquals(LIVE, queue.sdkAccepted(second.token))
    }

    @Test
    fun lobbyResetKeepsControl() {
        val queue = NearbySendQueue()
        queue.offer(endpoint = LIVE, bytes = byteArrayOf(1), isReplay = true)
        val oldReplay = checkNotNull(queue.take(endpoint = LIVE, nowMs = 0))
        queue.offer(endpoint = LIVE, bytes = byteArrayOf(2), isReplay = false)
        val activeControl = checkNotNull(queue.take(endpoint = LIVE, nowMs = 0))
        queue.offer(endpoint = LIVE, bytes = byteArrayOf(3), isReplay = false)
        queue.offer(endpoint = LIVE, bytes = byteArrayOf(4), isReplay = true)
        queue.offer(endpoint = "other", bytes = byteArrayOf(5), isReplay = true)
        queue.offer(endpoint = "other", bytes = byteArrayOf(6), isReplay = false)

        queue.clearReplays()
        queue.clearReplays()

        assertEquals(-1L, queue.snapshot(endpoint = LIVE, nowMs = 1).replayAgeMs)
        assertEquals(0, queue.snapshot(endpoint = LIVE, nowMs = 1).replayQueued)
        assertEquals(0, queue.snapshot(endpoint = "other", nowMs = 1).replayQueued)
        assertNull(queue.complete(oldReplay.token))
        assertNull(queue.sdkAccepted(oldReplay.token))
        assertEquals(emptyList<NearbySendQueue.Transfer>(), queue.expiredReplays(TIMEOUT_MS))
        assertNull(queue.take(endpoint = LIVE, nowMs = 1))
        assertEquals(LIVE, queue.complete(activeControl.token))
        val lobbyControl = checkNotNull(queue.take(endpoint = LIVE, nowMs = 1))
        assertArrayEquals(byteArrayOf(3), lobbyControl.bytes)
        queue.complete(lobbyControl.token)
        val otherControl = checkNotNull(queue.take(endpoint = "other", nowMs = 1))
        assertArrayEquals(byteArrayOf(6), otherControl.bytes)
        queue.complete(otherControl.token)
        assertNull(queue.take(endpoint = LIVE, nowMs = 1))
        assertNull(queue.take(endpoint = "other", nowMs = 1))

        queue.offer(endpoint = LIVE, bytes = byteArrayOf(7), isReplay = true)
        val newReplay = checkNotNull(queue.take(endpoint = LIVE, nowMs = 1))
        assertNull(queue.complete(oldReplay.token))
        assertNull(queue.take(endpoint = LIVE, nowMs = 1))
        assertEquals(LIVE, queue.complete(newReplay.token))
    }

    private companion object {
        const val TIMEOUT_MS = NearbyLimits.REPLAY_TRANSFER_TIMEOUT_MS
        const val LIVE = "live"
        const val NEXT_ROUND: Byte = 100
    }
}
