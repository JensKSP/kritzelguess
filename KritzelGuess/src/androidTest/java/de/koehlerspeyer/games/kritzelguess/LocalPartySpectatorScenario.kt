/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess

import android.os.SystemClock
import androidx.test.platform.app.InstrumentationRegistry
import de.koehlerspeyer.games.kritzelguess.game.multiplayer.MultiplayerMatchPhase
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue

private const val SPECTATOR_CLOCK_CHECK_MS = 1_500L
private const val SPECTATOR_CLOCK_MARGIN_MS = 300L

internal fun LocalPartyScenario.spectatorLoss() {
    drawing(1)
    if (!config.isSpectator) {
        trace()
        recognized()
    }
    await("first Survival elimination", LocalPartyScenario.ROUND_WAIT_MS) {
        controller.state.value.match?.phase == MultiplayerMatchPhase.REVEAL
    }
    val first = checkNotNull(controller.state.value.match)
    assertEquals(config.participantCount - 1, checkNotNull(first.round).recognizedCount)
    val spectator = first.players.single { it.name == config.name(config.spectatorRole) }
    assertEquals(1, spectator.eliminatedRound)
    assertEquals(config.participantCount - 1, first.activePlayers.size)
    barrier(stage = "spectator_eliminated", marker = "spectator-next")
    if (!config.isSpectator) click("multiplayer_next")
    drawing(2)
    if (config.isSpectator) {
        barrier(stage = "spectator_loss_ready", marker = "spectator-drop")
        val hold = LocalRadioHold(controller.session)
        hold.start()
        try {
            defeat()
            journal.publish("spectator_defeated")
            await("all devices checked spectator loss") { journal.marker("spectator-done").exists() }
        } finally {
            hold.release(isRestartNeeded = false)
        }
    } else {
        checkSpectatorDoesNotPause()
    }
}

private fun LocalPartyScenario.checkSpectatorDoesNotPause() {
    val sawPause = AtomicBoolean(false)
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    InstrumentationRegistry.getInstrumentation().runOnMainSync {
        scope.launch {
            controller.state.collect { state ->
                if (state.match?.isPaused == true) sawPause.set(true)
            }
        }
    }
    try {
        barrier(stage = "spectator_loss_ready", marker = "spectator-drop")
        await("spectator shown as missing") {
            config.name(config.spectatorRole) in controller.state.value.missingPlayerNames
        }
        val elapsedBefore = controller.game.state.value.elapsedMilliseconds
        SystemClock.sleep(SPECTATOR_CLOCK_CHECK_MS)
        val elapsedAfter = controller.game.state.value.elapsedMilliseconds
        assertTrue(
            "Active clock must continue",
            elapsedAfter - elapsedBefore >= SPECTATOR_CLOCK_CHECK_MS - SPECTATOR_CLOCK_MARGIN_MS,
        )
        assertFalse("A disconnected eliminated spectator must never pause the group", sawPause.get())
        trace()
        recognized()
        await("remaining players recognized early", LocalPartyScenario.ROUND_WAIT_MS) {
            val match = controller.state.value.match
            match?.round?.number == 2 && match.phase == MultiplayerMatchPhase.REVEAL
        }
        assertEquals(
            config.participantCount - 1,
            checkNotNull(checkNotNull(controller.state.value.match).round).recognizedCount,
        )
        await("spectator reservation removed", LocalPartyScenario.DEFEAT_WAIT_MS) {
            controller.lobby.value.players.size == config.participantCount - 1
        }
        assertFalse(sawPause.get())
        assertFalse(controller.lobby.value.isDefeated)
        journal.publish("spectator_group_continued", JSONObject().put("spectatorNeverPausedGroup", true))
        journal.screenshot("spectator_removed")
        await("all devices checked spectator loss") { journal.marker("spectator-done").exists() }
    } finally {
        scope.cancel()
    }
}
