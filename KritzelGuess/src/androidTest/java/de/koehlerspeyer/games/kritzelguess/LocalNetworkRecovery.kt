/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess

import androidx.test.platform.app.InstrumentationRegistry
import de.koehlerspeyer.games.kritzelguess.game.multiplayer.MultiplayerViewModel
import de.koehlerspeyer.games.kritzelguess.multiplayer.LobbyRole
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue

private const val RECOVERY_WAIT_MS = 30_000L

/** Drop only the game endpoint; wireless ADB and the device's Wi-Fi remain untouched. */
internal fun checkLocalRecovery(
    controller: MultiplayerViewModel,
    journal: LocalE2eJournal,
    isHost: Boolean,
    await: (String, Long, () -> Boolean) -> Unit,
) {
    val initial = controller.lobby.value
    val memberIds = initial.players.map { it.id }.toSet()
    val observedDrop = AtomicBoolean(false)
    val observerScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    val observer = observeLoss(controller, observedDrop, observerScope)
    try {
        journal.publish("reconnect_observer_ready")
        await("both reconnect observers ready", RECOVERY_WAIT_MS) { journal.marker("drop").exists() }
        if (isHost) {
            val guest = initial.players.single { it.id != initial.selfId }
            journal.publish("dropping_game_endpoint")
            InstrumentationRegistry.getInstrumentation().runOnMainSync {
                val endpoint = checkNotNull(controller.session.peerEndpoints[guest.id])
                controller.session.dropConnection(endpoint)
            }
        }
        await("real Nearby disconnection", RECOVERY_WAIT_MS) { observedDrop.get() }
        journal.publish("disconnection_observed")
        await("same identity reconnected", RECOVERY_WAIT_MS) {
            val state = controller.lobby.value
            state.players.map { it.id }.toSet() == memberIds &&
                state.players.all { it.isConnected } &&
                state.role == if (isHost) LobbyRole.HOST else LobbyRole.GUEST
        }
        val resumed = controller.lobby.value
        assertTrue(observedDrop.get())
        assertEquals(initial.selfId, resumed.selfId)
        assertEquals(initial.hostId, resumed.hostId)
        assertEquals(memberIds, resumed.players.map { it.id }.toSet())
        assertNull("Reconnect must prove the session credential without another code dialog", resumed.verification)
        journal.publish(
            "reconnected",
            JSONObject()
                .put("reconnectOriginalIds", JSONArray(memberIds.toList()))
                .put("reconnectSameIds", true)
                .put("reconnectWithoutCode", true),
        )
        await("both devices recovered before configuration", RECOVERY_WAIT_MS) { journal.marker("configure").exists() }
    } finally {
        observer.cancel()
        observerScope.cancel()
    }
}

private fun observeLoss(
    controller: MultiplayerViewModel,
    observedDrop: AtomicBoolean,
    scope: CoroutineScope,
): Job {
    var result: Job? = null
    InstrumentationRegistry.getInstrumentation().runOnMainSync {
        result = scope.launch {
            controller.lobby.collect { state ->
                if (state.players.any { !it.isConnected }) observedDrop.set(true)
            }
        }
    }
    return checkNotNull(result)
}
