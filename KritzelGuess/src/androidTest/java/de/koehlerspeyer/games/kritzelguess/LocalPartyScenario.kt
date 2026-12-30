/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess

import android.os.SystemClock
import de.koehlerspeyer.games.kritzelguess.game.GamePhase
import de.koehlerspeyer.games.kritzelguess.game.multiplayer.MultiplayerMatchPhase
import de.koehlerspeyer.games.kritzelguess.game.multiplayer.MultiplayerViewModel
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue

// The real UI fixture supplies its drawing and result waits alongside the existing UI actions.
@Suppress("LongParameterList")
internal class LocalPartyScenario(
    val config: LocalPartyConfig,
    val journal: LocalPartyJournal,
    val controller: MultiplayerViewModel,
    val assertTag: (String) -> Unit,
    val assertNoTag: (String) -> Unit,
    val click: (String) -> Unit,
    val awaitFinalResultsUi: () -> Unit,
    val awaitDrawingUi: () -> Unit,
) {
    fun await(label: String, timeout: Long = WAIT_MS, condition: () -> Boolean) {
        val deadline = SystemClock.elapsedRealtime() + timeout
        var lastStatus = 0L
        while (!condition()) {
            check(SystemClock.elapsedRealtime() < deadline) { "Timed out: $label; ${journal.snapshot()}" }
            if (SystemClock.elapsedRealtime() - lastStatus >= STATUS_MS) {
                journal.publish("waiting", JSONObject().put("waitingFor", label))
                lastStatus = SystemClock.elapsedRealtime()
            }
            SystemClock.sleep(POLL_MS)
        }
    }

    fun barrier(stage: String, marker: String = stage) {
        journal.publish(stage)
        await("runner barrier $marker") { journal.marker(marker).exists() }
    }

    fun drawing(number: Int) {
        await("shared drawing round $number", MODEL_WAIT_MS) {
            val match = controller.state.value.match
            val selfId = controller.lobby.value.selfId
            val isActive = match?.run { activePlayers.any { it.id == selfId } } == true
            match?.round?.number == number &&
                match.phase == MultiplayerMatchPhase.DRAWING &&
                (!isActive || controller.game.state.value.isDrawingEnabled)
        }
        val match = checkNotNull(controller.state.value.match)
        journal.publish("drawing_$number", JSONObject().put("targetId", checkNotNull(match.round).targetId))
    }

    fun trace() {
        awaitDrawingUi()
        // Nearby can change its radio during a match. The short pause for everyone covers the paper.
        await("running round before drawing") { controller.state.value.match?.pausedAtMs == null }
        val round = checkNotNull(checkNotNull(controller.state.value.match).round)
        assertFalse("Bundled ONNX is required", controller.game.state.value.isDemo)
        val strokes =
            LocalReferenceTrace.draw(controller.game, round.targetId) { count ->
                journal.publish("tracing", JSONObject().put("tracedStrokes", count))
            }
        assertTrue("Actual reference ink must be drawn", strokes > 0)
    }

    fun recognized() {
        await("real ONNX recognition", ROUND_WAIT_MS) { controller.game.state.value.phase == GamePhase.Recognized }
        journal.publish("recognized")
    }

    fun defeat() {
        await("sticky connection defeat", DEFEAT_WAIT_MS) {
            controller.lobby.value.isDefeated && controller.state.value.isConnectionDefeat
        }
        assertTrue(controller.state.value.missingPlayerNames.isNotEmpty())
        assertTrue(controller.lobby.value.isIsolated)
        assertEquals(0L, controller.lobby.value.hostEpoch)
        assertFalse(controller.lobby.value.isMigrating)
        assertTag("multiplayer_defeat")
        assertNoTag("multiplayer_notice")
        journal.screenshot("defeat")
    }

    companion object {
        const val WAIT_MS = 60_000L
        const val MODEL_WAIT_MS = 90_000L
        const val ROUND_WAIT_MS = 45_000L
        const val DEFEAT_WAIT_MS = 35_000L
        private const val STATUS_MS = 1_000L
        private const val POLL_MS = 50L
    }
}
