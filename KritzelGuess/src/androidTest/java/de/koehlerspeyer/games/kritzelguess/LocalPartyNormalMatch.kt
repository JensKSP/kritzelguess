/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess

import android.os.SystemClock
import de.koehlerspeyer.games.kritzelguess.drawing.DrawingReplayEventType
import de.koehlerspeyer.games.kritzelguess.game.GameMode
import de.koehlerspeyer.games.kritzelguess.game.multiplayer.MultiplayerMatchPhase
import de.koehlerspeyer.games.kritzelguess.game.multiplayer.MultiplayerOutcome
import de.koehlerspeyer.games.kritzelguess.game.multiplayer.MultiplayerRound
import de.koehlerspeyer.games.kritzelguess.game.multiplayer.activeElapsedMs
import de.koehlerspeyer.games.kritzelguess.ml.DrawingDifficulty
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue

private const val POINTS_ROUNDS = 3
private const val DEADLINE_MARGIN_MS = 300L

internal fun LocalPartyScenario.fullMatch() {
    val rounds =
        when {
            config.scenario == "host-elimination" -> 1
            config.isSurvival -> config.participantCount - 1
            else -> POINTS_ROUNDS
        }
    val difficulties = mutableSetOf<DrawingDifficulty>()
    repeat(rounds) { index ->
        val number = index + 1
        drawing(number)
        val round = checkNotNull(checkNotNull(controller.state.value.match).round)
        difficulties += round.difficulty
        checkActualDifficulty(round)
        if (config.role in drawingRoles(number)) {
            trace()
            recognized()
        }
        await("complete shared round $number", LocalPartyScenario.ROUND_WAIT_MS) {
            val match = controller.state.value.match
            match?.round?.number == number && match.phase == MultiplayerMatchPhase.REVEAL
        }
        checkNormalRound(number)
        barrier(stage = "normal_round_checked_$number", marker = "round-$number")
        advanceNormalRound()
    }
    if (config.mode == GameMode.RANDOM) assertEquals(DrawingDifficulty.entries.toSet(), difficulties)
    completeNormalMatch(rounds)
}

private fun LocalPartyScenario.advanceNormalRound() {
    val match = checkNotNull(controller.state.value.match)
    val isAdvanceRequired =
        when {
            match.phase != MultiplayerMatchPhase.REVEAL -> false
            match.isMatchFinished -> config.isHost
            else -> match.activePlayers.any { it.id == controller.lobby.value.selfId }
        }
    if (isAdvanceRequired) click("multiplayer_next")
}

private fun LocalPartyScenario.checkActualDifficulty(round: MultiplayerRound) {
    if (config.mode == GameMode.INCREASING) {
        val expected = listOf(DrawingDifficulty.EASY, DrawingDifficulty.MEDIUM, DrawingDifficulty.HARD)
        assertEquals("Increasing must follow Easy, Medium, Difficult", expected[round.number - 1], round.difficulty)
    }
    val fixed = config.mode.fixedModel
    if (fixed != null) assertEquals(fixed, round.difficulty)
    if (controller.lobby.value.selfId in round.participantIds) {
        val game = controller.game.state.value
        assertEquals(round.targetId, game.target)
        assertEquals(round.difficulty, game.selectedModel)
        assertFalse(game.isDemo)
        assertTrue(checkNotNull(controller.game.catalog).ids.contains(round.targetId))
    }
}

private fun LocalPartyScenario.drawingRoles(number: Int): List<String> =
    when {
        config.scenario == "host-elimination" -> config.memberRoles.drop(1)
        config.isSurvival -> config.memberRoles.take(config.participantCount - number)
        number == 1 -> listOf("host")
        number == 2 -> config.memberRoles
        else -> emptyList()
    }

private fun LocalPartyScenario.checkNormalRound(number: Int) {
    val match = checkNotNull(controller.state.value.match)
    val round = checkNotNull(match.round)
    val recognizedIds = round.results.filter { it.outcome == MultiplayerOutcome.RECOGNIZED }.map { it.playerId }.toSet()
    val expectedNames = drawingRoles(number).map { config.name(it) }.toSet()
    val players = controller.lobby.value.players
    val expectedIds = players.filter { it.name in expectedNames }.map { it.id }.toSet()
    assertTrue(round.isFinalized)
    assertEquals(expectedIds, recognizedIds)
    assertEquals(round.participantIds.toSet(), round.results.map { it.playerId }.toSet())
    val elapsed = match.activeElapsedMs(SystemClock.elapsedRealtime() + controller.state.value.clockOffsetMs)
    if (!config.isSurvival && number == 2) {
        assertTrue("Every participant recognized must end the round early", elapsed < round.durationMs)
    } else {
        assertTrue(
            "A blank participant keeps the round open until timeout",
            elapsed >= round.durationMs - DEADLINE_MARGIN_MS,
        )
    }
    if (recognizedIds.isEmpty()) {
        assertTrue(round.isExampleShown)
        assertTag("expected_doodle")
        // Everyone's time-lapse stays next to the example.
        assertTag("multiplayer_replay_grid")
    } else {
        assertFalse(round.isExampleShown)
        await("all recognized players' real replays") {
            recognizedIds.all { id ->
                controller.state.value.replays[id]?.run { events.any { it.type == DrawingReplayEventType.BEGIN } } ==
                    true
            }
        }
        assertTag("multiplayer_replay_grid")
    }
    if (config.isSurvival) checkElimination(number)
    journal.recordRound(round, elapsed)
    journal.screenshot("round_$number")
}

private fun LocalPartyScenario.checkElimination(number: Int) {
    val match = checkNotNull(controller.state.value.match)
    val eliminatedRole =
        if (config.scenario == "host-elimination") "host" else config.memberRoles[config.participantCount - number]
    val eliminated = match.players.single { it.name == config.name(eliminatedRole) }
    assertEquals(number, eliminated.eliminatedRound)
    assertTrue(match.activePlayers.none { it.id == eliminated.id })
    if (eliminatedRole == "host") assertTrue(match.isMatchFinished)
}
