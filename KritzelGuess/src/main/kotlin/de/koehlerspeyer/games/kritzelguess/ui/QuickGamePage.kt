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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.QuestionMark
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import de.koehlerspeyer.games.kritzelguess.R
import de.koehlerspeyer.games.kritzelguess.game.GameState

private val CARDS_MAX_WIDTH = 560.dp

/** One card for each quick game, with the rules in the corner and the high scores below. */
@Composable
internal fun QuickGamePage(state: GameState, actions: HomeActions, onBack: () -> Unit) {
    HomePageFrame(
        title = stringResource(R.string.quick_game),
        onBack = onBack,
        action = {
            RoundButton(
                icon = Icons.Rounded.QuestionMark,
                description = stringResource(R.string.how_to_play),
                onClick = actions.onHelp,
                tag = "how_to_play",
            )
        },
    ) { _, height ->
        Column(
            Modifier.widthIn(max = CARDS_MAX_WIDTH).fillMaxWidth().padding(end = 4.dp, top = 8.dp, bottom = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            val isReady = !state.isLoading && state.error == null
            QuickGame.entries.forEach { game ->
                QuickGameCard(game = game, isReady = isReady, minHeight = cardHeight(height)) {
                    actions.onQuickGame(game)
                }
            }
            HomeDoor(DoorLook(tag = "high_scores", color = MaterialTheme.colorScheme.surface), actions.onHighScores) {
                Row(
                    Modifier.heightIn(min = 56.dp).padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
                ) {
                    Icon(Icons.Rounded.EmojiEvents, contentDescription = null, modifier = Modifier.size(28.dp))
                    Text(stringResource(R.string.high_scores), style = MaterialTheme.typography.titleMedium)
                }
            }
            HomeNotices(state)
        }
    }
}

// Tall pages get bigger cards.
private fun cardHeight(page: Dp) = (page / CARD_SHARE).coerceIn(minimumValue = 96.dp, maximumValue = 150.dp)

private const val CARD_SHARE = 5.5f

@Composable
private fun QuickGameCard(game: QuickGame, isReady: Boolean, minHeight: Dp, onClick: () -> Unit) {
    val color = MaterialTheme.colorScheme.secondaryContainer
    HomeDoor(DoorLook(tag = game.tag, color = color, isEnabled = isReady), onClick) {
        Row(
            Modifier.heightIn(min = minHeight).padding(horizontal = 18.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            Icon(game.icon, contentDescription = null, modifier = Modifier.size(52.dp))
            DoorText(title = stringResource(game.title), hint = stringResource(game.hint))
        }
    }
}
