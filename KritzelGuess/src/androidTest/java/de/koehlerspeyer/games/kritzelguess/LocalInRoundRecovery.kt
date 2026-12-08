/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess

import android.annotation.SuppressLint
import android.os.SystemClock
import androidx.test.platform.app.InstrumentationRegistry
import de.koehlerspeyer.games.kritzelguess.game.multiplayer.MultiplayerViewModel
import de.koehlerspeyer.games.kritzelguess.game.multiplayer.activeElapsedMs
import de.koehlerspeyer.games.kritzelguess.multiplayer.NearbyMultiplayerSession
import kotlin.math.abs
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue

private const val PAUSE_WAIT_MS = 30_000L
private const val FROZEN_CHECK_MS = 1_500L
private const val ELAPSED_MARGIN_MS = 100L
private const val RADIO_STOP_INTERVAL_MS = 100L

/** Instrumentation-only radio teardown uses actual Nearby APIs, never production simulation flags. */
@SuppressLint("MissingPermission")
internal class LocalRadioHold(private val session: NearbyMultiplayerSession) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    fun start() {
        InstrumentationRegistry.getInstrumentation().runOnMainSync {
            session.peerEndpoints.values.toList().forEach(session::dropConnection)
            scope.launch {
                while (isActive && !session.state.value.isDefeated) {
                    session.radio.stop()
                    session.client.stopAllEndpoints()
                    delay(RADIO_STOP_INTERVAL_MS)
                }
            }
        }
    }

    fun release(isRestartNeeded: Boolean) {
        scope.cancel()
        if (isRestartNeeded) {
            InstrumentationRegistry.getInstrumentation().runOnMainSync { session.startRadio() }
        }
    }
}

internal fun checkInRoundRecovery(
    controller: MultiplayerViewModel,
    journal: LocalE2eJournal,
    await: (String, Long, () -> Boolean) -> Unit,
    assertPausedUi: () -> Unit,
) {
    journal.publish("pause_observer_ready")
    await("both devices ready for in-round drop", PAUSE_WAIT_MS) { journal.marker("pause-drop").exists() }
    val hold = LocalRadioHold(controller.session)
    hold.start()
    try {
        await("paused drawing clocks and missing names", PAUSE_WAIT_MS) {
            controller.state.value.match?.isPaused == true &&
                controller.game.state.value.isPaused &&
                controller.state.value.missingPlayerNames.isNotEmpty()
        }
        val oldInk = controller.game.document.snapshot().strokes
        val oldLocalElapsed = controller.game.state.value.elapsedMilliseconds
        val pausedMatch = checkNotNull(controller.state.value.match)
        val oldSharedElapsed =
            pausedMatch.activeElapsedMs(SystemClock.elapsedRealtime() + controller.state.value.clockOffsetMs)
        assertPausedUi()
        journal.publish(
            "pause_observed",
            JSONObject()
                .put("pauseLocalElapsedMs", oldLocalElapsed)
                .put("pauseSharedElapsedMs", oldSharedElapsed)
                .put("pauseStrokeCount", oldInk.size),
        )
        await("both devices observed pause", PAUSE_WAIT_MS) { journal.marker("pause-check").exists() }
        SystemClock.sleep(FROZEN_CHECK_MS)
        assertEquals(oldInk, controller.game.document.snapshot().strokes)
        assertTrue(
            abs(controller.game.state.value.elapsedMilliseconds - oldLocalElapsed) <= ELAPSED_MARGIN_MS,
        )
        val stillPaused = checkNotNull(controller.state.value.match)
        assertEquals(
            oldSharedElapsed,
            stillPaused.activeElapsedMs(SystemClock.elapsedRealtime() + controller.state.value.clockOffsetMs),
        )
        journal.screenshot("paused")
        journal.publish("pause_frozen")
        await("both devices checked frozen ink and clocks", PAUSE_WAIT_MS) { journal.marker("pause-release").exists() }
    } finally {
        hold.release(isRestartNeeded = true)
    }
    await("automatic resume without Ready", PAUSE_WAIT_MS) {
        controller.state.value.match?.isPaused == false &&
            !controller.game.state.value.isPaused &&
            controller.lobby.value.players.all { it.isConnected }
    }
    journal.publish("pause_resumed", JSONObject().put("resumedWithoutReady", true))
    await("both devices resumed", PAUSE_WAIT_MS) { journal.marker("pause-complete").exists() }
}
