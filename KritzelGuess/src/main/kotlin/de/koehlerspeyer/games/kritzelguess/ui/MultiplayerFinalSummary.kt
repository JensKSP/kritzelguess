/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.StopCircle
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import de.koehlerspeyer.games.kritzelguess.R
import de.koehlerspeyer.games.kritzelguess.game.GameFormat
import de.koehlerspeyer.games.kritzelguess.game.multiplayer.MultiplayerMatchPhase
import de.koehlerspeyer.games.kritzelguess.game.multiplayer.MultiplayerMatchState
import de.koehlerspeyer.games.kritzelguess.game.multiplayer.MultiplayerRound

/** After the match: a trophy, the winner or tie, and in All you can draw why the game ended. */
@Composable
internal fun FinalHeader(match: MultiplayerMatchState, hostId: String?) {
    val isInterrupted = match.phase == MultiplayerMatchPhase.INTERRUPTED
    val scheme = MaterialTheme.colorScheme
    Column(
        Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (isInterrupted) {
            HeroIcon(
                icon = Icons.Rounded.StopCircle,
                container = scheme.errorContainer,
                content = scheme.onErrorContainer,
            )
        } else {
            // A finished match is a little Kirchweih: a lad and a lass dance either side of the trophy.
            Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Schuhplattler()
                HeroIcon(
                    icon = Icons.Rounded.EmojiEvents,
                    container = scheme.secondaryContainer,
                    content = scheme.onSecondaryContainer,
                )
                DirndlDancer()
            }
        }
        Text(
            stringResource(if (isInterrupted) R.string.mp_interrupted else R.string.mp_match_results),
            style = MaterialTheme.typography.headlineMedium,
            textAlign = TextAlign.Center,
        )
        if (!isInterrupted && match.isMatchFinished) {
            Text(
                text = winnerHeadline(match),
                style = MaterialTheme.typography.titleLarge,
                textAlign = TextAlign.Center,
                modifier = Modifier.testTag("multiplayer_winner"),
            )
            if (multiplayerWinners(match).size > 1) RobotAside(stringResource(R.string.robot_tie))
            survivalEndReason(match, hostId)?.let { reason -> StatusPill(Icons.Rounded.Flag, stringResource(reason)) }
        }
    }
}

@Composable
private fun winnerHeadline(match: MultiplayerMatchState): String {
    // Forfeits never win; equal best scores are a tie.
    val winners = multiplayerWinners(match)
    return when (winners.size) {
        0 -> stringResource(R.string.mp_no_winner)
        1 -> stringResource(R.string.mp_winner, winners.single().name)
        else -> stringResource(R.string.mp_tie, winners.joinToString { it.name })
    }
}

private fun survivalEndReason(match: MultiplayerMatchState, hostId: String?): Int? {
    if (match.settings.format != GameFormat.ALL_YOU_CAN_DRAW) return null
    val roundNumber = match.round?.number
    val isHostEliminated =
        roundNumber != null && match.players.any { it.id == hostId && it.eliminatedRound == roundNumber }
    return when {
        isHostEliminated -> R.string.mp_end_host_eliminated
        match.activePlayers.isEmpty() -> R.string.mp_end_no_survivors
        match.activePlayers.size == 1 -> R.string.mp_end_one_survivor
        else -> null
    }
}

/** Points challenge: every round's points per player, folded away until asked for. */
@Composable
internal fun RoundBreakdown(match: MultiplayerMatchState) {
    if (match.settings.format != GameFormat.POINTS_CHALLENGE || match.history.isEmpty()) return
    var isExpanded by rememberSaveable(match.matchId) { mutableStateOf(false) }
    StickerCard(Modifier.fillMaxWidth().testTag("multiplayer_round_breakdown")) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            SectionTitle(Icons.Rounded.History, stringResource(R.string.mp_rounds), Modifier.weight(1f))
            TextButton(onClick = { isExpanded = !isExpanded }) {
                Icon(
                    if (isExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp),
                )
                Text(
                    stringResource(if (isExpanded) R.string.mp_hide_round_results else R.string.mp_show_round_results),
                    Modifier.padding(start = 4.dp),
                )
            }
        }
        if (isExpanded) match.history.forEach { round -> RoundBreakdownEntry(match, round) }
    }
}

@Composable
private fun RoundBreakdownEntry(match: MultiplayerMatchState, round: MultiplayerRound) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            text =
                stringResource(R.string.round_label, round.number, match.settings.rounds) +
                    " · " +
                    doodleName(round.targetId),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary,
        )
        round.results.forEach { result ->
            val name = match.players.firstOrNull { it.id == result.playerId }?.name.orEmpty()
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                PlayerAvatar(
                    name = name,
                    seat = match.seatOf(result.playerId),
                    symbol = match.symbolOf(result.playerId),
                    status = null,
                    size = 24.dp,
                )
                Text(name, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                Text(stringResource(R.string.points_label, result.points), style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}
