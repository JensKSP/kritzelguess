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
import androidx.compose.foundation.layout.RowScope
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
import androidx.compose.material.icons.rounded.SkipNext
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
import androidx.compose.ui.graphics.vector.ImageVector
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
internal fun DrawingTools(vm: GameViewModel, state: GameState, revision: Long, allowSkip: Boolean = true) {
    @Suppress("UNUSED_VARIABLE") val observed = revision
    val isEditable = state.isDrawingEnabled && !vm.document.hasActiveStroke
    val isUndoEnabled = isEditable && vm.document.isUndoAvailable
    val isClearEnabled = isEditable && !vm.document.isEmpty
    // Three equal tools with the label under the icon, so longer translated labels
    // never squeeze their neighbours on a narrow phone.
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        ToolButton(
            icon = Icons.AutoMirrored.Rounded.Undo,
            label = stringResource(R.string.undo),
            enabled = isUndoEnabled,
            onClick = vm::undo,
        )
        ToolButton(
            icon = Icons.Rounded.DeleteOutline,
            label = stringResource(R.string.clear),
            enabled = isClearEnabled,
            onClick = vm::clear,
        )
        if (allowSkip) {
            ToolButton(
                icon = Icons.Rounded.SkipNext,
                label = stringResource(R.string.skip),
                enabled = state.isDrawingEnabled,
                onClick = vm::skip,
            )
        }
    }
}

@Composable
private fun RowScope.ToolButton(icon: ImageVector, label: String, enabled: Boolean, onClick: () -> Unit) {
    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier.weight(1f).heightIn(min = 52.dp),
        shape = MaterialTheme.shapes.medium,
        contentPadding = PaddingValues(horizontal = 4.dp, vertical = 6.dp),
        border = toolBorder(enabled),
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(20.dp))
            Text(text = label, style = MaterialTheme.typography.labelMedium, maxLines = 1, softWrap = false)
        }
    }
}

// Active tools get the comic ink outline; disabled ones keep Material's faded border.
@Composable
private fun toolBorder(enabled: Boolean): BorderStroke =
    if (enabled) inkBorder(1.5.dp) else ButtonDefaults.outlinedButtonBorder(enabled = false)

@Composable
internal fun GuessPanel(state: GameState, onHistory: () -> Unit) {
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
            LatestGuess(state, onHistory)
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
private fun LatestGuess(state: GameState, onHistory: () -> Unit) {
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
                text = doodleName(prediction.label),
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
