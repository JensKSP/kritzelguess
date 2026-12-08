/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui

import androidx.activity.compose.BackHandler
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import de.koehlerspeyer.games.kritzelguess.R

/** Both system Back and visible Leave actions pass through the same irreversible-exit guard. */
@Composable
internal fun rememberMultiplayerLeaveAction(
    isConfirmationRequired: Boolean,
    isHost: Boolean,
    onLeave: () -> Unit,
): () -> Unit {
    var isConfirmationShown by rememberSaveable { mutableStateOf(false) }
    val requestLeave = {
        if (isConfirmationRequired) {
            isConfirmationShown = true
        } else {
            onLeave()
        }
    }
    BackHandler(onBack = requestLeave)
    if (isConfirmationShown) {
        AlertDialog(
            onDismissRequest = { isConfirmationShown = false },
            modifier = Modifier.testTag("multiplayer_leave_dialog"),
            title = { Text(stringResource(R.string.mp_leave_title)) },
            text = { Text(stringResource(if (isHost) R.string.mp_leave_body else R.string.mp_leave_guest_body)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        isConfirmationShown = false
                        onLeave()
                    },
                    modifier = Modifier.testTag("multiplayer_leave_confirm"),
                ) {
                    Text(stringResource(R.string.mp_leave))
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { isConfirmationShown = false },
                    modifier = Modifier.testTag("multiplayer_leave_cancel"),
                ) {
                    Text(stringResource(R.string.mp_cancel))
                }
            },
        )
    }
    return requestLeave
}
