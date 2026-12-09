/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.multiplayer

import android.content.Context
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.cancel
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test

/** Exercise the real session's lobby transition without opening radio connections. */
class NearbyReplayCleanupTest {
    @Test
    fun lobbyTransitionDropsReplays() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        instrumentation.runOnMainSync {
            // Isolate this owner from the application's singleton and its background maintenance job.
            val constructor = NearbyMultiplayerSession::class.java.getDeclaredConstructor(Context::class.java)
            constructor.isAccessible = true
            val session = constructor.newInstance(instrumentation.targetContext)
            try {
                val field = NearbyOutbox::class.java.getDeclaredField("queue")
                field.isAccessible = true
                val queue = field.get(session.outbox) as NearbySendQueue
                queue.offer(endpoint = "host", bytes = byteArrayOf(1), isReplay = true)
                val replay = checkNotNull(queue.take(endpoint = "host", nowMs = 0))
                queue.offer(endpoint = "host", bytes = byteArrayOf(2), isReplay = true)
                queue.offer(endpoint = "host", bytes = byteArrayOf(3), isReplay = false)
                session.mutableState.value = session.state.value.copy(role = LobbyRole.GUEST, isInMatch = true)

                session.setInMatch(false)

                assertFalse(session.state.value.isInMatch)
                assertEquals(0, queue.snapshot(endpoint = "host", nowMs = 1).replayQueued)
                assertNull(queue.complete(replay.token))
                val control = checkNotNull(queue.take(endpoint = "host", nowMs = 1))
                assertArrayEquals(byteArrayOf(3), control.bytes)
                queue.complete(control.token)
                assertNull(queue.take(endpoint = "host", nowMs = 1))
            } finally {
                session.scope.cancel()
            }
        }
    }
}
