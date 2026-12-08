/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess

import android.os.SystemClock
import de.koehlerspeyer.games.kritzelguess.game.multiplayer.MultiplayerMatchPhase
import de.koehlerspeyer.games.kritzelguess.game.multiplayer.MultiplayerViewModel
import de.koehlerspeyer.games.kritzelguess.multiplayer.LobbyRole
import org.json.JSONObject
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue

private const val ISOLATION_WAIT_MS = 35_000L
private const val GRACE_MIN_MS = 19_900L

/** With two physically separated session endpoints there is no surviving connected group. */
internal fun checkPermanentIsolation(
    controller: MultiplayerViewModel,
    journal: LocalE2eJournal,
    await: (String, Long, () -> Boolean) -> Unit,
    assertDefeatUi: () -> Unit,
) {
    await("active match before permanent isolation", ISOLATION_WAIT_MS) {
        controller.state.value.match?.phase == MultiplayerMatchPhase.DRAWING &&
            controller.game.state.value.isDrawingEnabled
    }
    journal.publish("isolation_ready")
    await("both devices ready to isolate", ISOLATION_WAIT_MS) { journal.marker("isolate").exists() }
    val hold = LocalRadioHold(controller.session)
    hold.start()
    try {
        await("all verified game links lost", ISOLATION_WAIT_MS) { controller.lobby.value.isIsolated }
        val since = checkNotNull(controller.session.isolatedAt)
        await("explicit connection defeat", ISOLATION_WAIT_MS) {
            controller.lobby.value.isDefeated && controller.state.value.isConnectionDefeat
        }
        val elapsed = SystemClock.elapsedRealtime() - since
        assertTrue("Grace must not be skipped", elapsed >= GRACE_MIN_MS)
        assertTrue("An isolated player must not wait indefinitely", elapsed <= ISOLATION_WAIT_MS)
        assertFalse(
            "Isolation must retain a loser screen, not create an own lobby",
            controller.lobby.value.role == LobbyRole.ALONE,
        )
        assertTrue(controller.lobby.value.missingPlayerIds.isNotEmpty())
        assertTrue(controller.state.value.missingPlayerNames.isNotEmpty())
        assertDefeatUi()
        journal.screenshot("defeat")
        journal.publish(
            "defeated",
            JSONObject()
                .put("isolationDefeatAfterMs", elapsed)
                .put("noSingletonVictory", true)
                .put("keptDefeatScreen", true),
        )
        await("both devices lost", ISOLATION_WAIT_MS) { journal.marker("defeat").exists() }
    } finally {
        hold.release(isRestartNeeded = false)
    }
}
