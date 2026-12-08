/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess

import android.os.SystemClock
import de.koehlerspeyer.games.kritzelguess.game.multiplayer.MultiplayerMatchPhase
import de.koehlerspeyer.games.kritzelguess.multiplayer.LobbyRole
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue

private const val NO_REJOIN_MS = 2_000L
private const val NO_REJOIN_POLL_MS = 50L

internal fun LocalPartyScenario.completeNormalMatch(rounds: Int) {
    await("shared final results") { controller.state.value.match?.phase == MultiplayerMatchPhase.COMPLETE }
    val match = checkNotNull(controller.state.value.match)
    assertTrue(match.isMatchFinished)
    assertEquals(rounds, match.history.size)
    assertEquals(config.participantCount, match.standings.size)
    assertFalse(controller.lobby.value.isDefeated)
    assertFalse(controller.state.value.isConnectionDefeat)
    val host = checkNotNull(controller.lobby.value.hostId)
    when (config.scenario) {
        "normal-points" -> {
            match.players.forEach { player ->
                assertEquals(if (player.id == host) 2 else 1, player.completedRounds)
            }
        }
        "normal-survival" -> {
            assertEquals(host, match.activePlayers.single().id)
            assertEquals(host, match.standings.first().playerId)
        }
        "host-elimination" -> {
            assertEquals(config.participantCount - 1, match.activePlayers.size)
            assertTrue(match.activePlayers.none { it.id == host })
        }
    }
    awaitFinalResultsUi()
    journal.screenshot("results")
    barrier(stage = "normal_results", marker = "normal-results")
    checkNormalLobbyReturn()
}

private fun LocalPartyScenario.checkNormalLobbyReturn() {
    if (config.isHost) click("multiplayer_return_lobby")
    await("whole party returned to lobby") {
        controller.state.value.match == null && controller.lobby.value.players.size == config.participantCount
    }
    val oldSelf = controller.lobby.value.selfId
    val removedRole = config.memberRoles.last()
    if (config.isHost) {
        val removed = controller.lobby.value.players.single { it.name == config.name(removedRole) }
        click("kick_${removed.id}")
    }
    if (config.role == removedRole) {
        await("removed guest gets own lobby") { controller.lobby.value.role == LobbyRole.ALONE }
        assertNotEquals(
            "Deliberately reopening must revoke the former identity",
            oldSelf,
            controller.lobby.value.selfId,
        )
        assertEquals(R.string.mp_connection_removed, controller.lobby.value.notice)
        val start = SystemClock.elapsedRealtime()
        while (SystemClock.elapsedRealtime() - start < NO_REJOIN_MS) {
            assertEquals(LobbyRole.ALONE, controller.lobby.value.role)
            SystemClock.sleep(NO_REJOIN_POLL_MS)
        }
    } else {
        await("remaining lobby retained") { controller.lobby.value.players.size == config.participantCount - 1 }
        assertEquals(oldSelf, controller.lobby.value.selfId)
        assertTrue(controller.lobby.value.players.none { it.name == config.name(removedRole) })
    }
    barrier(stage = "normal_removed", marker = "normal-removed")
}
