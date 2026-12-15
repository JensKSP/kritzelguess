/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import de.koehlerspeyer.games.kritzelguess.R
import de.koehlerspeyer.games.kritzelguess.game.GameState
import de.koehlerspeyer.games.kritzelguess.game.RoundOutcome
import de.koehlerspeyer.games.kritzelguess.game.RoundResult
import de.koehlerspeyer.games.kritzelguess.game.resultsForPlayer

/**
 * One card per player, best first, with that player's rounds as small tappable tiles. Four players and twelve rounds
 * fit one phone screen this way; a tile opens that round's guess history.
 */
@Composable
internal fun PlayerScores(state: GameState, historyActions: HistoryActions) {
    val totals = playerTotals(state)
    val hasScores = totals.any { it > 0 }
    Text(stringResource(R.string.player_scores), style = MaterialTheme.typography.titleMedium)
    state.players.indices
        .sortedByDescending { totals[it] }
        .forEach { player ->
            // Equal totals share a rank, so a tie gives two gold medals. When nobody scored, nobody gets a medal,
            // matching the "No winner" headline.
            val rank = if (hasScores) 1 + totals.count { it > totals[player] } else null
            Surface(
                modifier = Modifier.fillMaxWidth().testTag("player_score_$player"),
                shape = MaterialTheme.shapes.medium,
                color =
                    if (rank == 1) {
                        MaterialTheme.colorScheme.secondaryContainer
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerLow
                    },
                border = inkBorder(1.5.dp),
            ) {
                Column(
                    Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        HeartMedal(rank)
                        Text(state.players[player], Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                        Text(
                            stringResource(R.string.points_label, totals[player]),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        state.roundResults.forEachIndexed { index, result ->
                            if (result.playerIndex == player) {
                                RoundTile(
                                    result = result,
                                    label =
                                        historyActions.displayName(result.target).replaceFirstChar { it.titlecase() },
                                    onClick = { historyActions.onHistory(index) },
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                    }
                }
            }
        }
}

private fun playerTotals(state: GameState): List<Int> =
    state.players.indices.map { player -> state.resultsForPlayer(player).sumOf { it.points } }

/**
 * Pass and play ends at the maypole: the winner's name piped on a gingerbread heart, a cow in a flower crown cheering,
 * and "Sauber" for the winner as the headline, or a tie, or no winner when nobody scored.
 */
@Composable
internal fun PassAndPlayWinner(state: GameState) {
    val totals = playerTotals(state)
    val best = totals.maxOrNull() ?: 0
    val winners = state.players.filterIndexed { index, _ -> totals[index] == best }
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            MaypoleArt(Modifier.size(width = 48.dp, height = 150.dp))
            GingerbreadHeart(
                text = if (best == 0) "" else winners.joinToString(" & "),
                modifier = Modifier.padding(bottom = 10.dp),
                size = DpSize(width = 124.dp, height = 110.dp),
                style = MaterialTheme.typography.titleLarge,
            )
            CowFace(Modifier.size(width = 72.dp, height = 51.dp))
        }
        Text(
            text =
                when {
                    best == 0 -> stringResource(R.string.mp_no_winner)
                    winners.size == 1 -> stringResource(R.string.local_winner_cheer, winners.single())
                    else -> stringResource(R.string.mp_tie, winners.joinToString())
                },
            style = MaterialTheme.typography.headlineLarge,
            textAlign = TextAlign.Center,
            modifier = Modifier.testTag("local_winner"),
        )
        if (best > 0 && winners.size > 1) RobotAside(stringResource(R.string.robot_tie))
    }
}

@Composable
private fun RoundTile(result: RoundResult, label: String, onClick: () -> Unit, modifier: Modifier) {
    val isRecognized = result.outcome == RoundOutcome.RECOGNIZED
    Surface(
        onClick = onClick,
        modifier = modifier,
        shape = MaterialTheme.shapes.small,
        color = if (isRecognized) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.surfaceVariant,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
    ) {
        Column(Modifier.padding(horizontal = 8.dp, vertical = 4.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = stringResource(R.string.points_label, result.points),
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color =
                    if (isRecognized) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
