/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Leaderboard
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import de.koehlerspeyer.games.kritzelguess.R
import de.koehlerspeyer.games.kritzelguess.game.GameFormat
import de.koehlerspeyer.games.kritzelguess.game.multiplayer.MultiplayerMatchPlayer
import de.koehlerspeyer.games.kritzelguess.game.multiplayer.MultiplayerMatchState
import de.koehlerspeyer.games.kritzelguess.game.multiplayer.MultiplayerStanding
import de.koehlerspeyer.games.kritzelguess.ui.theme.Ink
import de.koehlerspeyer.games.kritzelguess.ui.theme.Senf

/** Ranked players with a medal, avatar, name, score and a short note for anyone out or gone. */
@Composable
internal fun Standings(match: MultiplayerMatchState) {
    val isPoints = match.settings.format == GameFormat.POINTS_CHALLENGE
    val ranked =
        match.standings.mapNotNull { standing ->
            match.players.firstOrNull { it.id == standing.playerId }?.let { player -> standing to player }
        }
    StickerCard(Modifier.fillMaxWidth().testTag("multiplayer_standings")) {
        SectionTitle(Icons.Rounded.Leaderboard, stringResource(R.string.mp_standings))
        ranked.forEach { (standing, player) ->
            StandingRow(player = player, seat = match.seatOf(player.id), standing = standing, isPoints = isPoints)
        }
    }
}

@Composable
private fun StandingRow(player: MultiplayerMatchPlayer, seat: Int, standing: MultiplayerStanding, isPoints: Boolean) {
    val score =
        if (isPoints) {
            stringResource(R.string.points_label, standing.points)
        } else {
            stringResource(R.string.mp_drawings_count, standing.completedRounds)
        }
    val note = standingNote(player)
    val description = listOfNotNull(standing.rank?.let { "$it." }, player.name, score, note).joinToString(" ")
    Surface(
        Modifier.fillMaxWidth().clearAndSetSemantics { contentDescription = description },
        shape = MaterialTheme.shapes.medium,
        color =
            if (standing.rank == 1) {
                MaterialTheme.colorScheme.secondaryContainer.copy(alpha = WINNER_TINT)
            } else {
                Color.Transparent
            },
    ) {
        Row(
            Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            RankMedal(standing.rank)
            PlayerAvatar(
                name = player.name,
                seat = seat,
                symbol = player.symbol,
                status = if (standing.rank == null) SeatStatus.LEFT else null,
                size = 40.dp,
            )
            Column(Modifier.weight(1f)) {
                Text(
                    text = player.name,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                note?.let { text ->
                    Text(
                        text = text,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            if (isPoints) {
                Text(score, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            } else {
                RecognizedScore(standing.completedRounds)
            }
        }
    }
}

@Composable
private fun RecognizedScore(count: Int) {
    // All you can draw counts recognized drawings: a tick and the number; the row reads it out in full.
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Icon(
            imageVector = Icons.Rounded.CheckCircle,
            contentDescription = null,
            modifier = Modifier.size(20.dp),
            tint = SuccessGreen,
        )
        Text(count.toString(), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun standingNote(player: MultiplayerMatchPlayer): String? {
    val eliminatedRound = player.eliminatedRound
    return when {
        player.isForfeited -> stringResource(R.string.mp_forfeited)
        eliminatedRound != null -> stringResource(R.string.mp_elimination_round, eliminatedRound)
        !player.isConnected -> stringResource(R.string.mp_disconnected)
        else -> null
    }
}

@Composable
internal fun RankMedal(rank: Int?) {
    // Gold, silver and bronze stickers for the top three; plain numbers below; nothing for players who left.
    val color =
        when (rank) {
            1 -> Senf
            2 -> Silver
            3 -> Bronze
            else -> MaterialTheme.colorScheme.surfaceContainerHigh
        }
    Box(Modifier.size(32.dp), contentAlignment = Alignment.Center) {
        if (rank != null) {
            Surface(
                modifier = Modifier.size(32.dp),
                shape = CircleShape,
                color = color,
                contentColor = Ink,
                border = inkBorder(1.5.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(rank.toString(), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

private val Silver = Color(0xFFD9DEE6)
private val Bronze = Color(0xFFE3A774)
private const val WINNER_TINT = 0.45f
