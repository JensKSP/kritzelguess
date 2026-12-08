/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess

import android.os.SystemClock
import de.koehlerspeyer.games.kritzelguess.game.GameFormat
import de.koehlerspeyer.games.kritzelguess.game.multiplayer.MultiplayerMatchPhase
import de.koehlerspeyer.games.kritzelguess.game.multiplayer.MultiplayerOutcome
import de.koehlerspeyer.games.kritzelguess.game.multiplayer.activeElapsedMs
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue

private const val SETTINGS_DURATION_MS = 120_000L
private const val BEYOND_MINIMUM_MS = 35_000L
private const val TIMEOUT_WAIT_MS = 100_000L
private const val STABILITY_MS = 2_000L

private fun LocalPartyScenario.awaitSettingsMinimum(): Long {
    drawing(1)
    val initial = checkNotNull(controller.state.value.match)
    val initialRound = checkNotNull(initial.round)
    assertEquals(GameFormat.POINTS_CHALLENGE, initial.settings.format)
    assertEquals(1, initial.settings.rounds)
    assertEquals(SETTINGS_DURATION_MS, initialRound.durationMs)
    assertEquals(config.participantCount, initialRound.participantIds.size)
    assertEquals(SETTINGS_DURATION_MS, controller.game.state.value.roundDurationMs)
    assertFalse(controller.game.state.value.isDemo)
    val localStart = checkNotNull(initialRound.startsAtMs) - controller.state.value.clockOffsetMs
    await("real clock beyond the 30-second minimum", BEYOND_MINIMUM_MS + LocalPartyScenario.WAIT_MS) {
        SystemClock.elapsedRealtime() - localStart >= BEYOND_MINIMUM_MS
    }
    val running = checkNotNull(controller.state.value.match)
    assertEquals(MultiplayerMatchPhase.DRAWING, running.phase)
    assertFalse(running.isPaused)
    assertTrue(running.history.isEmpty())
    assertTrue(checkNotNull(running.round).results.isEmpty())
    assertTrue(controller.game.state.value.isDrawingEnabled)
    assertTrue(controller.game.state.value.roundTimeLeftMs > 0)
    assertBlankSettingsInput()
    journal.publish(
        "settings_running",
        JSONObject().put("observedWallMs", SystemClock.elapsedRealtime() - localStart),
    )
    journal.screenshot("settings_35_seconds")
    barrier(stage = "settings_running")
    return localStart
}

internal fun LocalPartyScenario.settingsMatch() {
    val localStart = awaitSettingsMinimum()
    await("shared 120-second timeout", TIMEOUT_WAIT_MS) {
        controller.state.value.match?.phase == MultiplayerMatchPhase.REVEAL
    }
    val completed = checkNotNull(controller.state.value.match)
    val round = checkNotNull(completed.round)
    val observedWallMs = SystemClock.elapsedRealtime() - localStart
    assertTrue("Actual round must remain active for 120 seconds", observedWallMs >= SETTINGS_DURATION_MS)
    assertTrue(
        completed.activeElapsedMs(SystemClock.elapsedRealtime() + controller.state.value.clockOffsetMs) >=
            SETTINGS_DURATION_MS,
    )
    assertTrue(completed.isMatchFinished)
    assertTrue(round.isFinalized)
    assertEquals(1, round.number)
    assertEquals(listOf(round), completed.history)
    assertEquals(round.participantIds.toSet(), round.results.map { it.playerId }.toSet())
    assertEquals(config.participantCount, round.results.size)
    round.results.forEach { result ->
        assertEquals(MultiplayerOutcome.TIMED_OUT, result.outcome)
        assertEquals(SETTINGS_DURATION_MS, result.elapsedMs)
        assertEquals(0, result.points)
    }
    assertEquals(setOf(1), completed.standings.map { it.rank }.toSet())
    assertTrue(completed.players.all { it.totalPoints == 0 && it.completedRounds == 0 })
    assertTrue(round.isExampleShown)
    assertTag("expected_doodle")
    assertFalse(controller.game.state.value.isDrawingEnabled)
    assertEquals(0L, controller.game.state.value.roundTimeLeftMs)
    assertBlankSettingsInput()
    journal.recordRound(
        round,
        completed.activeElapsedMs(SystemClock.elapsedRealtime() + controller.state.value.clockOffsetMs),
    )
    journal.publish("settings_timeout", JSONObject().put("observedWallMs", observedWallMs))
    journal.screenshot("settings_timeout")
    val stabilityDeadline = SystemClock.elapsedRealtime() + STABILITY_MS
    await("timeout result stability") { SystemClock.elapsedRealtime() >= stabilityDeadline }
    assertEquals(round, controller.state.value.match?.round)
    assertEquals(listOf(round), controller.state.value.match?.history)
    barrier(stage = "normal_round_checked_1", marker = "round-1")
    if (config.isHost) click("multiplayer_next")
    completeNormalMatch(1)
}

private fun LocalPartyScenario.assertBlankSettingsInput() {
    val game = controller.game.state.value
    assertTrue(controller.game.document.isEmpty)
    assertEquals(0, game.guessAttempts)
    assertTrue(game.guessHistory.isEmpty())
}
