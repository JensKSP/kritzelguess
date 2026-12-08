/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import de.koehlerspeyer.games.kritzelguess.R
import de.koehlerspeyer.games.kritzelguess.game.GameFormat
import de.koehlerspeyer.games.kritzelguess.game.multiplayer.MultiplayerMatchPhase
import de.koehlerspeyer.games.kritzelguess.game.multiplayer.MultiplayerMatchState

@Composable
internal fun MultiplayerFinalSummary(match: MultiplayerMatchState, hostId: String?) {
    if (!match.isMatchFinished || match.phase == MultiplayerMatchPhase.INTERRUPTED) return
    if (match.settings.format == GameFormat.ALL_YOU_CAN_DRAW) {
        MultiplayerSurvivalEndReason(match, hostId)
    }
    if (match.phase == MultiplayerMatchPhase.COMPLETE) {
        val winners = multiplayerWinners(match)
        val headline =
            when (winners.size) {
                0 -> stringResource(R.string.mp_no_winner)
                1 -> stringResource(R.string.mp_winner, winners.single().name)
                else -> stringResource(R.string.mp_tie, winners.joinToString { it.name })
            }
        Text(headline, style = MaterialTheme.typography.headlineMedium)
        if (match.settings.format == GameFormat.POINTS_CHALLENGE) {
            MultiplayerRoundBreakdown(match)
        }
    }
}

@Composable
private fun MultiplayerSurvivalEndReason(match: MultiplayerMatchState, hostId: String?) {
    val roundNumber = match.round?.number
    val isHostEliminated =
        roundNumber != null &&
            match.players.any {
                it.id == hostId && it.eliminatedRound == roundNumber
            }
    val reason =
        when {
            isHostEliminated -> R.string.mp_end_host_eliminated
            match.activePlayers.isEmpty() -> R.string.mp_end_no_survivors
            match.activePlayers.size == 1 -> R.string.mp_end_one_survivor
            else -> null
        }
    if (reason != null) {
        Text(stringResource(reason), style = MaterialTheme.typography.bodyLarge)
    }
}

@Composable
private fun MultiplayerRoundBreakdown(match: MultiplayerMatchState) {
    var isExpanded by remember(match.matchId) { mutableStateOf(false) }
    TextButton(onClick = { isExpanded = !isExpanded }) {
        Text(stringResource(if (isExpanded) R.string.mp_hide_round_results else R.string.mp_show_round_results))
    }
    if (isExpanded) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            match.history.forEach { round ->
                Text(stringResource(R.string.round_label, round.number, match.settings.rounds))
                round.results.forEach { result ->
                    val name = match.players.firstOrNull { it.id == result.playerId }?.name.orEmpty()
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(name, Modifier.weight(1f))
                        Text(stringResource(R.string.points_label, result.points))
                    }
                }
            }
        }
    }
}
