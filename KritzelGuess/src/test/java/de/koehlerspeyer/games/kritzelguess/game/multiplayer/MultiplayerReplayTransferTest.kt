/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.game.multiplayer

import de.koehlerspeyer.games.kritzelguess.drawing.DrawingBounds
import de.koehlerspeyer.games.kritzelguess.drawing.DrawingReplay
import de.koehlerspeyer.games.kritzelguess.drawing.DrawingReplayCodec
import de.koehlerspeyer.games.kritzelguess.drawing.DrawingReplayEvent
import de.koehlerspeyer.games.kritzelguess.drawing.DrawingReplayEventType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MultiplayerReplayTransferTest {
    @Test
    fun relayCompleteReplay() {
        val world = World()
        val replay = fixture()
        world.guest.offer(replay, finished = true)
        world.pump()
        assertEquals(replay, world.host.results.last().second)
        assertEquals(replay, world.other.results.last().second)
        assertTrue(
            world.sent
                .filter { it.packet.type == MultiplayerPacketType.REPLAY }
                .all {
                    MultiplayerAppWire.encode(it.packet).size <= 8 * 1024
                },
        )
    }

    @Test
    fun retryDroppedChunkAndAck() {
        val world = World()
        var hasDroppedChunk = false
        var hasDroppedAck = false
        world.drop = { delivery ->
            when {
                !hasDroppedChunk && delivery.packet.type == MultiplayerPacketType.REPLAY -> {
                    hasDroppedChunk = true
                    true
                }
                !hasDroppedAck && delivery.packet.type == MultiplayerPacketType.REPLAY_ACK -> {
                    hasDroppedAck = true
                    true
                }
                else -> {
                    false
                }
            }
        }
        val replay = fixture()
        world.guest.offer(replay, finished = true)
        world.pump(120)
        assertTrue(hasDroppedChunk && hasDroppedAck)
        assertEquals(replay, world.host.results.last().second)
        assertEquals(replay, world.other.results.last().second)
    }

    @Test
    fun rejectHybridFinalReplay() {
        val world = World()
        val previous = fixture(xOffset = 0f)
        val final = fixture(xOffset = 100f)
        world.guest.offer(previous, finished = false)
        world.pump()
        assertTrue(world.host.results.isEmpty())
        world.guest.offer(final, finished = true)
        // Old parts have exactly the same lengths. The receiver must not publish a mixture.
        world.pump(1)
        assertTrue(world.host.results.isEmpty())
        world.pump()
        assertTrue(world.host.results.all { it.second == final })
        assertTrue(world.other.results.all { it.second == final })
    }

    @Test
    fun resendAfterReconnect() {
        val world = World()
        val replay = fixture()
        world.guest.offer(replay, finished = true)
        world.pump()
        world.guest.connections = emptyList()
        world.pump(1)
        world.host.transfer.reset("match", 1)
        world.host.results.clear()
        world.guest.connections = listOf("host")
        world.guest.offer(replay, finished = true)
        world.pump()
        assertEquals(replay, world.host.results.last().second)
    }

    @Test
    fun pretransferReducesFinalTraffic() {
        val world = World()
        val final = fixture()
        world.guest.offer(final.copy(events = final.events.dropLast(2)), finished = false)
        world.pump()
        val initialFrames = world.sent.count { it.sender == "guest" && it.packet.type == MultiplayerPacketType.REPLAY }
        assertTrue(world.host.results.isEmpty())
        assertTrue(world.other.results.isEmpty())
        world.sent.clear()
        world.guest.offer(final, finished = true)
        world.pump()
        val finalFrames = world.sent.count { it.sender == "guest" && it.packet.type == MultiplayerPacketType.REPLAY }
        assertTrue(finalFrames < initialFrames)
        assertEquals(final, world.host.results.single().second)
        assertEquals(final, world.other.results.single().second)
    }

    @Test
    fun finalReplayIsImmutable() {
        val world = World()
        val replay = fixture()
        world.guest.offer(replay, finished = true)
        world.pump()
        val originalFrame = world.sent.first { it.sender == "guest" && it.packet.type == MultiplayerPacketType.REPLAY }
        world.host.receive("guest", originalFrame.packet)
        assertEquals(1, world.host.results.size)
        world.guest.transfer.reset("match", 1)
        world.guest.offer(fixture(xOffset = 100f), finished = true)
        world.pump()
        assertEquals(replay, world.host.results.single().second)
        assertEquals(replay, world.other.results.single().second)
    }

    @Test
    fun rejectWrongSourceAndFrame() {
        val world = World()
        world.guest.offer(fixture(), finished = true)
        world.guest.transfer.tick(0, listOf("host"))
        val frame = world.inbox.removeFirst().packet
        val initialSize = world.sent.size
        world.host.receive("guest", frame.copy(round = 2))
        world.host.receive("guest", frame.copy(matchId = "other"))
        world.host.receive("other", frame)
        world.host.receive("guest", frame.copy(payload = frame.payload.copyOf(3)))
        world.host.receive("guest", frame.copy(type = MultiplayerPacketType.RESULT))
        assertEquals(initialSize, world.sent.size)
        assertTrue(world.host.results.isEmpty())
        // A guest accepts relays only from its actual host, not another allowed player ID.
        world.other.receive("guest", frame)
        assertEquals(initialSize, world.sent.size)
    }

    @Test
    fun rejectUnfinishedFinalReplay() {
        val world = World()
        val active = fixture().let { it.copy(events = it.events.dropLast(2)) }
        world.guest.offer(active, finished = true)
        world.pump()
        assertFalse(active.isIncomplete)
        assertTrue(world.host.results.isEmpty())
    }

    @Test
    fun closedSessionDoesNotResend() {
        val world = World()
        world.guest.offer(fixture(), finished = true)
        world.pump()
        // Both the original owner and the host relay have buffered the finished drawing.
        world.guest.transfer.reset("", 0)
        world.host.transfer.reset("", 0)
        world.sent.clear()
        world.guest.transfer.tick(world.now + 1_000, listOf("host"))
        world.host.transfer.tick(world.now + 1_000, listOf("guest", "other", "new-peer"))
        assertTrue("A closed session must not resend its retained drawings", world.sent.isEmpty())

        // Unacknowledged chunks must also stop retrying after closure.
        world.guest.transfer.reset("another-match", 1)
        world.guest.offer(fixture(), finished = true)
        world.guest.transfer.tick(world.now + 2_000, listOf("host"))
        assertTrue(world.sent.isNotEmpty())
        world.guest.transfer.reset("", 0)
        world.sent.clear()
        world.guest.transfer.tick(world.now + 10_000, listOf("host"))
        assertTrue(world.sent.isEmpty())
    }

    @Test
    fun identityChangesBeforeSend() {
        var localId = "before-open"
        val packets = mutableListOf<MultiplayerPacket>()
        val transfer =
            MultiplayerReplayTransfer(
                selfId = { localId },
                send = { _, packet -> packets += packet },
                onReplay = { _, _ -> error("Unexpected incoming replay") },
            )
        localId = "guest"
        transfer.reset("match", 1)
        transfer.offer(DrawingReplayCodec.encode(fixture()), finished = true, peers = listOf("host"))
        transfer.tick(0, listOf("host"))
        val packet = packets.single()
        val chunk = checkNotNull(MultiplayerReplayWire.decode(packet.payload))
        assertEquals("guest", chunk.playerId)
        val world = World()
        val stale = packet.copy(payload = MultiplayerReplayWire.encode(chunk.copy(playerId = "before-open")))
        world.host.receive("guest", stale)
        assertTrue(world.sent.isEmpty())
        world.host.receive("before-open", packet)
        assertTrue(world.sent.isEmpty())
        world.host.receive("guest", packet)
        assertEquals(MultiplayerPacketType.REPLAY_ACK, world.sent.single().packet.type)
    }

    private fun fixture(xOffset: Float = 0f): DrawingReplay {
        val events = buildList {
            add(DrawingReplayEvent(type = DrawingReplayEventType.BEGIN, timeMs = 0, strokeId = 1, x = xOffset, y = 10f))
            repeat(1800) { index ->
                add(
                    DrawingReplayEvent(
                        type = DrawingReplayEventType.POINT,
                        timeMs = index + 1L,
                        strokeId = 1,
                        x = index + xOffset,
                        y = 20f,
                    ),
                )
            }
            add(DrawingReplayEvent(type = DrawingReplayEventType.END, timeMs = 1801, strokeId = 1))
            add(DrawingReplayEvent(type = DrawingReplayEventType.LOCK, timeMs = 2000))
        }
        return DrawingReplay(
            bounds = DrawingBounds(left = 0f, top = 0f, right = 2048f, bottom = 1024f),
            brushWidth = 24f,
            durationMs = 2000,
            events = events,
        )
    }

    private data class Delivery(val sender: String, val receiver: String, val packet: MultiplayerPacket)

    private class World {
        val inbox = ArrayDeque<Delivery>()
        val sent = mutableListOf<Delivery>()
        var drop: (Delivery) -> Boolean = { false }
        var now = 0L
        val host = Peer("host", true, listOf("guest", "other"))
        val guest = Peer("guest", false, listOf("host"))
        val other = Peer("other", false, listOf("host"))
        private val nodes = listOf(host, guest, other).associateBy { it.id }

        fun pump(ticks: Int = 80) {
            repeat(ticks) { _ ->
                now += 250
                nodes.values.forEach { peer -> peer.transfer.tick(now, peer.connections) }
                while (inbox.isNotEmpty()) {
                    val delivery = inbox.removeFirst()
                    if (!drop(delivery)) nodes.getValue(delivery.receiver).receive(delivery.sender, delivery.packet)
                }
            }
        }

        inner class Peer(val id: String, private val isHosting: Boolean, var connections: List<String>) {
            val results = mutableListOf<Pair<String, DrawingReplay>>()
            val transfer =
                MultiplayerReplayTransfer(
                        selfId = { id },
                        send = { destination, packet ->
                            val delivery = Delivery(sender = id, receiver = destination, packet = packet)
                            sent += delivery
                            inbox += delivery
                        },
                        onReplay = { player, replay -> results += player to replay },
                    )
                    .apply { reset("match", 1) }

            fun offer(replay: DrawingReplay, finished: Boolean) {
                transfer.offer(DrawingReplayCodec.encode(replay), finished, connections)
            }

            fun receive(sender: String, packet: MultiplayerPacket) {
                transfer.receive(
                    sender = sender,
                    packet = packet,
                    allowedIds = setOf("host", "guest", "other"),
                    host = isHosting,
                    peers = connections,
                )
            }
        }
    }
}
