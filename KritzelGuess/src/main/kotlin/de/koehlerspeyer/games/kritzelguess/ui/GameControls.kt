/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import de.koehlerspeyer.games.kritzelguess.R
import de.koehlerspeyer.games.kritzelguess.game.GamePhase
import de.koehlerspeyer.games.kritzelguess.game.GameState
import de.koehlerspeyer.games.kritzelguess.game.GameViewModel
import de.koehlerspeyer.games.kritzelguess.ui.theme.LocalDoodlePalette

@Composable
internal fun DrawingTools(vm: GameViewModel, state: GameState, revision: Long) {
    @Suppress("UNUSED_VARIABLE") val observed = revision
    val isEditable = state.isDrawingEnabled && !vm.document.hasActiveStroke
    val isUndoEnabled = isEditable && vm.document.isUndoAvailable
    val isClearEnabled = isEditable && !vm.document.isEmpty
    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        OutlinedButton(
            onClick = vm::undo,
            enabled = isUndoEnabled,
            modifier = Modifier.weight(1f).heightIn(min = 48.dp),
            contentPadding = PaddingValues(8.dp),
            border = toolBorder(isUndoEnabled),
        ) {
            Icon(Icons.AutoMirrored.Rounded.Undo, null, Modifier.size(18.dp))
            Spacer(Modifier.width(4.dp))
            Text(stringResource(R.string.undo), maxLines = 1)
        }
        OutlinedButton(
            onClick = vm::clear,
            enabled = isClearEnabled,
            modifier = Modifier.weight(1f).heightIn(min = 48.dp),
            contentPadding = PaddingValues(8.dp),
            border = toolBorder(isClearEnabled),
        ) {
            Icon(Icons.Rounded.DeleteOutline, null, Modifier.size(18.dp))
            Spacer(Modifier.width(4.dp))
            Text(stringResource(R.string.clear), maxLines = 1)
        }
        TextButton(
            onClick = vm::skip,
            enabled = state.isDrawingEnabled,
            modifier = Modifier.heightIn(min = 48.dp),
            contentPadding = PaddingValues(8.dp),
        ) {
            Text(stringResource(R.string.skip), maxLines = 1)
        }
    }
}

// Active tools get the comic ink outline; disabled ones keep Material's faded border.
@Composable
private fun toolBorder(enabled: Boolean): BorderStroke =
    if (enabled) inkBorder(1.5.dp) else ButtonDefaults.outlinedButtonBorder(enabled = false)

@Composable
internal fun GuessPanel(state: GameState, vm: GameViewModel, onHistory: () -> Unit) {
    Surface(
        modifier = Modifier.testTag("guess_panel"),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Column(
            Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = stringResource(if (state.isDemo) R.string.simulated_guesses else R.string.guesses),
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                )
                Text(
                    stringResource(R.string.attempt_count, state.guessAttempts),
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 1,
                )
            }
            GuessCountdown(state)
            LatestGuess(state, vm, onHistory)
        }
    }
}

@Composable
internal fun ReadyCard(state: GameState, viewModel: GameViewModel, modifier: Modifier = Modifier) {
    val shadow = LocalDoodlePalette.current.shadow
    Surface(
        modifier =
            modifier.padding(24.dp).widthIn(max = 360.dp).comicShadow(MaterialTheme.shapes.extraLarge, shadow, 6.dp),
        shape = MaterialTheme.shapes.extraLarge,
        border = inkBorder(),
    ) {
        Column {
            RautenBand()
            Column(
                Modifier.padding(28.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Text(stringResource(R.string.ready_title), style = MaterialTheme.typography.headlineLarge)
                if (state.isMultiplayer) {
                    Text(
                        stringResource(R.string.pass_to_player, state.players[state.currentPlayerIndex]),
                        style = MaterialTheme.typography.titleLarge,
                        modifier = Modifier.testTag("player_handoff"),
                    )
                }
                Text(stringResource(R.string.start_hint), style = MaterialTheme.typography.bodyLarge)
                Button(
                    onClick = viewModel::startRound,
                    enabled = state.isRoundStartEnabled,
                    modifier =
                        Modifier.fillMaxWidth()
                            .heightIn(min = 56.dp)
                            .comicShadow(MaterialTheme.shapes.medium, shadow, visible = state.isRoundStartEnabled)
                            .testTag("start_round"),
                    shape = MaterialTheme.shapes.medium,
                    border = if (state.isRoundStartEnabled) inkBorder() else null,
                ) {
                    Text(stringResource(R.string.start_round), style = MaterialTheme.typography.titleMedium)
                }
            }
        }
    }
}

@Composable
private fun GuessCountdown(state: GameState) {
    val remaining = (state.nextGuessAtMs - state.elapsedMilliseconds).coerceAtLeast(0)
    Text(
        text =
            if (remaining > 0) {
                stringResource(
                    if (state.guessAttempts == 0) {
                        R.string.first_guess_countdown
                    } else {
                        R.string.next_guess_countdown
                    },
                    remaining / MILLIS_PER_SECOND.toDouble(),
                )
            } else {
                stringResource(R.string.waiting_new_ink)
            },
        style = MaterialTheme.typography.bodySmall,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
}

@Composable
private fun LatestGuess(state: GameState, vm: GameViewModel, onHistory: () -> Unit) {
    // Reserve the same row for empty status and predictions so feedback never moves the drawing tools.
    Row(
        Modifier.fillMaxWidth().heightIn(min = 48.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (state.guessHistory.isEmpty()) {
            Text(
                text =
                    stringResource(
                        when {
                            state.phase == GamePhase.WaitingToDraw -> R.string.press_start_first
                            state.isDemo -> R.string.demo_no_model
                            else -> R.string.no_guess_yet
                        },
                    ),
                modifier = Modifier.weight(1f).testTag("fullscreen_guess"),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        state.guessHistory.lastOrNull()?.let { prediction ->
            Text(
                text = vm.catalog?.displayName(prediction.label) ?: prediction.label,
                modifier = Modifier.weight(1f).testTag("fullscreen_guess"),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.bodyMedium,
            )
            LinearProgressIndicator(
                progress = { prediction.confidence },
                modifier = Modifier.width(64.dp).height(5.dp),
                color = MaterialTheme.colorScheme.primary,
                // The default track is the mustard container, which would read as a second bar.
                trackColor = MaterialTheme.colorScheme.surfaceVariant,
            )
            Text(
                stringResource(
                    R.string.guess_percentage,
                    (prediction.confidence * CONFIDENCE_PERCENT_SCALE).toInt(),
                ),
                Modifier.width(40.dp),
                style = MaterialTheme.typography.labelMedium,
            )
        }
        TextButton(
            onClick = onHistory,
            modifier = Modifier.heightIn(min = 48.dp),
            contentPadding = PaddingValues(horizontal = 8.dp),
        ) {
            Text(stringResource(R.string.history_short))
        }
    }
}
