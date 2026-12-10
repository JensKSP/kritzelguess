/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.window.DialogProperties
import de.koehlerspeyer.games.kritzelguess.R
import de.koehlerspeyer.games.kritzelguess.game.GameState
import de.koehlerspeyer.games.kritzelguess.game.GameViewModel

@Composable
private fun EndGameDialog(onDismiss: () -> Unit, onConfirm: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.end_title)) },
        text = { Text(stringResource(R.string.end_body)) },
        confirmButton = { TextButton(onClick = onConfirm) { Text(stringResource(R.string.end_game)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.resume)) } },
    )
}

/** The end-game question doubles as the pause menu: the round clock stops while it is open. */
@Composable
internal fun PauseMenuEffect(gameViewModel: GameViewModel, isMenuOpen: Boolean) {
    LaunchedEffect(isMenuOpen) { gameViewModel.setMenuOpen(isMenuOpen) }
}

/** Offers Resume after the player left mid-drawing, and asks before a game is ended. */
@Composable
internal fun PauseDialogs(state: GameState, viewModel: GameViewModel, isMenuOpen: Boolean, onMenu: (Boolean) -> Unit) {
    if (isMenuOpen) {
        EndGameDialog(
            onDismiss = {
                onMenu(false)
                viewModel.continueRound()
            },
            onConfirm = {
                onMenu(false)
                viewModel.home()
            },
        )
    } else if (state.isResumeHeld && state.error == null) {
        // Only a local drawing round is held, so nearby games never show this dialog.
        PausedDialog(onContinue = viewModel::continueRound, onEnd = { onMenu(true) })
    }
}

@Composable
private fun PausedDialog(onContinue: () -> Unit, onEnd: () -> Unit) {
    AlertDialog(
        // Back continues, but a stray tap beside the dialog must not restart the clock.
        onDismissRequest = onContinue,
        modifier = Modifier.testTag("paused_dialog"),
        properties = DialogProperties(dismissOnClickOutside = false),
        title = { Text(stringResource(R.string.paused_title)) },
        text = { Text(stringResource(R.string.paused_body)) },
        confirmButton = {
            TextButton(onClick = onContinue, modifier = Modifier.testTag("continue_round")) {
                Text(stringResource(R.string.resume))
            }
        },
        dismissButton = { TextButton(onClick = onEnd) { Text(stringResource(R.string.end_game)) } },
    )
}
