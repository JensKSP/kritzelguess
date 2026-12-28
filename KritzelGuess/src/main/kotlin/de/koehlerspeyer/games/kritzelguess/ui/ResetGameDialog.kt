/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import de.koehlerspeyer.games.kritzelguess.R

/** Asks before the whole game is deleted, and says what follows. */
@Composable
internal fun ResetGameDialog(onReset: () -> Unit, onDismiss: () -> Unit) {
    DoodleDialog(
        title = stringResource(R.string.game_reset_title),
        onDismiss = onDismiss,
        modifier = Modifier.testTag("game_reset_dialog"),
        parts =
            DialogParts(
                icon = {
                    DialogIcon(
                        Icons.Rounded.DeleteOutline,
                        container = MaterialTheme.colorScheme.errorContainer,
                        content = MaterialTheme.colorScheme.onErrorContainer,
                    )
                },
                buttons = {
                    DialogButtons(
                        confirm =
                            DialogAction(
                                stringResource(R.string.game_reset_confirm),
                                onReset,
                                "game_reset_confirm",
                            ),
                        dismiss =
                            DialogAction(
                                stringResource(R.string.cancel_player_setup),
                                onDismiss,
                                "game_reset_cancel",
                            ),
                        isDestructive = true,
                    )
                },
            ),
    ) {
        Text(stringResource(R.string.game_reset_deleted), style = MaterialTheme.typography.bodyLarge)
        Text(stringResource(R.string.game_reset_after), style = MaterialTheme.typography.bodyLarge)
    }
}
