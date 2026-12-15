/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import de.koehlerspeyer.games.kritzelguess.R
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
internal fun ReadyCard(state: GameState, viewModel: GameViewModel, modifier: Modifier = Modifier) {
    val shadow = LocalDoodlePalette.current.shadow
    // Keyboard players land on Start, so Enter or Space begins the round; touch players see no focus ring.
    val startFocus = remember { FocusRequester() }
    val inputMode = LocalInputModeManager.current.inputMode
    LaunchedEffect(inputMode, state.isRoundStartEnabled) {
        if (inputMode == InputMode.Keyboard && state.isRoundStartEnabled) startFocus.requestFocus()
    }
    Surface(
        modifier =
            modifier.padding(24.dp).widthIn(max = 360.dp).comicShadow(MaterialTheme.shapes.extraLarge, shadow, 6.dp),
        shape = MaterialTheme.shapes.extraLarge,
        border = inkBorder(),
    ) {
        Column {
            RautenBand()
            Column(
                // A long name in a short window wraps the text, and Start stays reachable below it.
                Modifier.verticalScroll(rememberScrollState()).padding(28.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Text(stringResource(R.string.ready_title), style = MaterialTheme.typography.headlineLarge)
                if (state.isMultiplayer) PlayerHandoff(state.players[state.currentPlayerIndex])
                Text(stringResource(R.string.start_hint), style = MaterialTheme.typography.bodyLarge)
                Button(
                    onClick = viewModel::startRound,
                    enabled = state.isRoundStartEnabled,
                    modifier =
                        Modifier.fillMaxWidth()
                            .heightIn(min = 56.dp)
                            .focusRequester(startFocus)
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
private fun PlayerHandoff(name: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            text = stringResource(R.string.pass_to_player, name),
            style = MaterialTheme.typography.titleLarge,
            textAlign = TextAlign.Center,
            modifier = Modifier.testTag("player_handoff"),
        )
        RobotAside(stringResource(R.string.robot_handoff, name))
    }
}
