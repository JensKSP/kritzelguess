/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import de.koehlerspeyer.games.kritzelguess.R
import de.koehlerspeyer.games.kritzelguess.game.GameState
import de.koehlerspeyer.games.kritzelguess.game.GameViewModel

@Composable
private fun EndGameDialog(onDismiss: () -> Unit, onConfirm: () -> Unit) {
    DoodleDialog(
        title = stringResource(R.string.end_title),
        onDismiss = onDismiss,
        parts =
            DialogParts(
                kicker = stringResource(R.string.robot_leave),
                isPainted = true,
                isHeadingScrolling = true,
                icon = { DialogIcon(Icons.Rounded.Pause) },
                buttons = {
                    DialogButtons(
                        confirm =
                            DialogAction(
                                text = stringResource(R.string.end_game),
                                onClick = onConfirm,
                                tag = "end_game_confirm",
                            ),
                        dismiss =
                            DialogAction(
                                text = stringResource(R.string.resume),
                                onClick = onDismiss,
                                tag = "end_game_cancel",
                            ),
                        isDestructive = true,
                    )
                },
            ),
    ) {
        Text(stringResource(R.string.end_body), Modifier.fillMaxWidth(), textAlign = TextAlign.Center)
    }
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
    // Back continues, but a stray tap beside the dialog must not restart the clock.
    DoodleDialog(
        title = stringResource(R.string.paused_title),
        onDismiss = onContinue,
        modifier = Modifier.testTag("paused_dialog"),
        parts =
            DialogParts(
                icon = { DialogIcon(Icons.Rounded.Pause) },
                buttons = {
                    DialogButtons(
                        confirm =
                            DialogAction(
                                text = stringResource(R.string.resume),
                                onClick = onContinue,
                                tag = "continue_round",
                            ),
                        dismiss =
                            DialogAction(
                                text = stringResource(R.string.end_game),
                                onClick = onEnd,
                                tag = "paused_cancel",
                            ),
                    )
                },
                dismissal = Dismissal.BackOnly,
            ),
    ) {
        Text(stringResource(R.string.paused_body), Modifier.fillMaxWidth(), textAlign = TextAlign.Center)
    }
}
