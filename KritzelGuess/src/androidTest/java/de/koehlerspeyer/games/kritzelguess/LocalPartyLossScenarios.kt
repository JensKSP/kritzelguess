/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess

import android.os.SystemClock
import de.koehlerspeyer.games.kritzelguess.game.multiplayer.activeElapsedMs
import kotlin.math.abs
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue

private const val FREEZE_MS = 1_500L
private const val CLOCK_MARGIN_MS = 100L

internal fun LocalPartyScenario.activeGuestLoss() {
    drawing(1)
    if (!config.isVictim) trace()
    barrier(stage = "active_loss_ready", marker = "active-drop")
    val hold = if (config.isVictim) LocalRadioHold(controller.session) else null
    hold?.start()
    try {
        val expectedNames =
            if (config.isVictim) listOf(config.name("host")) else config.victimRoles.map { config.name(it) }
        await("all active players pause and identify every missing participant") {
            controller.state.value.match?.isPaused == true &&
                controller.game.state.value.isPaused &&
                controller.state.value.missingPlayerNames.containsAll(expectedNames)
        }
        val oldInk = controller.game.document.snapshot().strokes
        val oldElapsed = controller.game.state.value.elapsedMilliseconds
        val match = checkNotNull(controller.state.value.match)
        val sharedElapsed = match.activeElapsedMs(SystemClock.elapsedRealtime() + controller.state.value.clockOffsetMs)
        assertTag("multiplayer_paused")
        barrier(stage = "active_loss_paused", marker = "active-freeze")
        SystemClock.sleep(FREEZE_MS)
        assertEquals(oldInk, controller.game.document.snapshot().strokes)
        assertTrue(abs(oldElapsed - controller.game.state.value.elapsedMilliseconds) <= CLOCK_MARGIN_MS)
        val stillPaused = checkNotNull(controller.state.value.match)
        assertEquals(
            sharedElapsed,
            stillPaused.activeElapsedMs(SystemClock.elapsedRealtime() + controller.state.value.clockOffsetMs),
        )
        journal.publish("active_loss_frozen")
        if (config.isVictim) {
            defeat()
            journal.publish("active_victim_defeated")
        } else {
            await("automatic group continuation after missing reservations expire", LocalPartyScenario.DEFEAT_WAIT_MS) {
                val lobby = controller.lobby.value
                lobby.players.size == 2 &&
                    lobby.players.all { it.isConnected } &&
                    controller.state.value.match?.isPaused == false
            }
            assertEquals(oldInk, controller.game.document.snapshot().strokes)
            assertFalse(controller.lobby.value.isDefeated)
            assertFalse(checkNotNull(controller.state.value.match).isMatchFinished)
            recognized()
            journal.publish("active_group_continued", JSONObject().put("resumedWithoutReady", true))
            journal.screenshot("continued")
        }
        await("whole party checked active loss") { journal.marker("active-done").exists() }
    } finally {
        hold?.release(isRestartNeeded = false)
    }
}

internal fun LocalPartyScenario.hostLoss() {
    drawing(1)
    val originalHost = controller.lobby.value.hostId
    barrier(stage = "host_loss_ready", marker = "host-drop")
    val hold = if (config.isHost) LocalRadioHold(controller.session) else null
    hold?.start()
    try {
        await("fixed host link lost") { controller.lobby.value.isIsolated }
        val since = checkNotNull(controller.session.isolatedAt)
        defeat()
        assertEquals(originalHost, controller.lobby.value.hostId)
        val elapsed = SystemClock.elapsedRealtime() - since
        assertTrue(elapsed >= MIN_GRACE_MS)
        assertTrue(elapsed <= LocalPartyScenario.DEFEAT_WAIT_MS)
        journal.publish("host_loss_defeated", JSONObject().put("hostLossGraceMs", elapsed).put("noElection", true))
        await("every device ended the fixed-host match") { journal.marker("host-done").exists() }
    } finally {
        hold?.release(isRestartNeeded = false)
    }
}

private const val MIN_GRACE_MS = 19_900L
