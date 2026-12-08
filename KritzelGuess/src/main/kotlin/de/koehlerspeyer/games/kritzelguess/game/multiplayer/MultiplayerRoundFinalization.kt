/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.game.multiplayer

import de.koehlerspeyer.games.kritzelguess.game.GameFormat

internal fun MultiplayerRound.completed(players: List<MultiplayerMatchPlayer>): MultiplayerRound =
    copy(results = participantIds.map { id -> resultFor(id, players) }, isFinalized = true)

private fun MultiplayerRound.resultFor(id: String, players: List<MultiplayerMatchPlayer>): MultiplayerRoundResult =
    results.firstOrNull { it.playerId == id }
        ?: MultiplayerRoundResult(playerId = id, outcome = missingOutcome(id, players), elapsedMs = durationMs)

private fun missingOutcome(id: String, players: List<MultiplayerMatchPlayer>): MultiplayerOutcome {
    val player = players.firstOrNull { it.id == id }
    return when {
        player?.isForfeited == true -> MultiplayerOutcome.FORFEITED
        player?.isConnected == false -> MultiplayerOutcome.CONNECTION_LOST
        else -> MultiplayerOutcome.TIMED_OUT
    }
}

internal fun MultiplayerMatchPlayer.credited(round: MultiplayerRound, format: GameFormat): MultiplayerMatchPlayer {
    val result = round.results.firstOrNull { it.playerId == id } ?: return this
    val isRecognized = result.outcome == MultiplayerOutcome.RECOGNIZED
    val isEliminated = format == GameFormat.ALL_YOU_CAN_DRAW && !isRecognized
    return copy(
        totalPoints = totalPoints + result.points,
        completedRounds = completedRounds + if (isRecognized) 1 else 0,
        eliminatedRound = if (isEliminated) round.number else eliminatedRound,
    )
}
