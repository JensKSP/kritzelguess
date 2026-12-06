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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import de.koehlerspeyer.games.kritzelguess.R
import de.koehlerspeyer.games.kritzelguess.game.GamePhase
import de.koehlerspeyer.games.kritzelguess.game.GameState
import de.koehlerspeyer.games.kritzelguess.game.RoundOutcome
import de.koehlerspeyer.games.kritzelguess.ml.DoodleModel
import de.koehlerspeyer.games.kritzelguess.ui.theme.Ink
import de.koehlerspeyer.games.kritzelguess.ui.theme.Senf

private const val TIMER_TILT_DEGREES = 2f

@Composable
internal fun GameHeader(state: GameState, onExit: () -> Unit, promptMaxLines: Int) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        if (state.isMultiplayer) {
            Text(
                stringResource(R.string.player_turn, state.players[state.currentPlayerIndex]),
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.testTag("current_player"),
            )
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onExit, modifier = Modifier.size(48.dp)) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, stringResource(R.string.exit_game))
            }
            Column(Modifier.weight(1f)) {
                Text(
                    stringResource(R.string.round_label, state.currentRound, state.totalRounds),
                    style = MaterialTheme.typography.labelLarge,
                )
                Text(
                    text = stringResource(R.string.round_difficulty, modelDifficultyName(state.selectedModel)),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.testTag("round_difficulty"),
                )
            }
            Text(
                stringResource(R.string.points_label, state.remainingScore),
                modifier = Modifier.testTag("fullscreen_points"),
                style = MaterialTheme.typography.labelLarge,
            )
        }
        Text(
            text = stringResource(R.string.round_guessing_model, guessingModelName(state)),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.testTag("round_guessing_model"),
        )
        Text(
            stringResource(
                R.string.banked_progress,
                state.currentPlayerResults.count { it.outcome == RoundOutcome.RECOGNIZED },
                state.currentPlayerScore,
            ),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        DrawingPrompt(state, promptMaxLines)
    }
}

@Composable
private fun modelDifficultyName(model: DoodleModel): String =
    stringResource(
        when (model) {
            DoodleModel.QUICK_DRAW_100 -> R.string.mode_easy
            DoodleModel.QUICK_DRAW_200 -> R.string.mode_medium
            DoodleModel.QUICK_DRAW_345 -> R.string.mode_difficult
        },
    )

@Composable
private fun guessingModelName(state: GameState): String =
    stringResource(
        when {
            state.isLoading -> R.string.model_loading
            state.isDemo -> R.string.model_demo
            else ->
                when (state.selectedModel) {
                    DoodleModel.QUICK_DRAW_100 -> R.string.model_quick_draw_100
                    DoodleModel.QUICK_DRAW_200 -> R.string.model_se_resnet
                    DoodleModel.QUICK_DRAW_345 -> R.string.model_sketchformer
                }
        },
    )

@Composable
private fun DrawingPrompt(state: GameState, promptMaxLines: Int) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Column(Modifier.weight(1f)) {
            Text(
                stringResource(
                    if (state.phase == GamePhase.WaitingToDraw) {
                        R.string.prompt_hidden_label
                    } else {
                        R.string.draw_label
                    },
                ),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary,
            )
            Text(
                text =
                    if (state.phase == GamePhase.WaitingToDraw) {
                        stringResource(R.string.prompt_hidden)
                    } else {
                        state.target.replace(oldChar = '_', newChar = ' ').replaceFirstChar { it.titlecase() }
                    },
                style = MaterialTheme.typography.headlineLarge,
                maxLines = promptMaxLines,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.testTag("target"),
            )
        }
        // A mustard sticker in both themes: the clock is the one thing to find at a glance.
        Surface(
            modifier = Modifier.rotate(TIMER_TILT_DEGREES).testTag("fullscreen_time"),
            color = Senf,
            contentColor = Ink,
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(2.dp, Ink),
        ) {
            // A fixed minimum width keeps the prompt from shifting as the digits count down.
            Text(
                text = timeText(state.roundTimeLeftMs),
                modifier = Modifier.widthIn(min = 96.dp).padding(12.dp).testTag("timer"),
                style = MaterialTheme.typography.titleLarge.copy(fontFeatureSettings = "tnum"),
                textAlign = TextAlign.Center,
            )
        }
    }
}
