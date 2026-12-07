/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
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
    Text(stringResource(R.string.player_scores), style = MaterialTheme.typography.titleMedium)
    state.players.indices
        .sortedByDescending { index -> state.resultsForPlayer(index).sumOf { it.points } }
        .forEach { player ->
            Surface(
                modifier = Modifier.fillMaxWidth().testTag("player_score_$player"),
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.secondaryContainer,
                border = inkBorder(1.5.dp),
            ) {
                Column(
                    Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text(state.players[player], Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                        Text(
                            stringResource(R.string.points_label, state.resultsForPlayer(player).sumOf { it.points }),
                            style = MaterialTheme.typography.titleMedium,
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
