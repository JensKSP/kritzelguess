/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui

import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue

/**
 * Both system Back and visible Leave actions pass through the same irreversible-exit guard. Callers that show other
 * popups pass [confirmation] in, so they can step aside while the player decides.
 */
@Composable
internal fun rememberMultiplayerLeaveAction(
    isConfirmationRequired: Boolean,
    isHost: Boolean,
    confirmation: MutableState<Boolean> = rememberSaveable { mutableStateOf(false) },
    onLeave: () -> Unit,
): () -> Unit {
    var isConfirmationShown by confirmation
    val requestLeave = {
        if (isConfirmationRequired) {
            isConfirmationShown = true
        } else {
            onLeave()
        }
    }
    BackHandler(onBack = requestLeave)
    if (isConfirmationShown) {
        LeaveDialog(isHost = isHost, onDismiss = { isConfirmationShown = false }) {
            isConfirmationShown = false
            onLeave()
        }
    }
    return requestLeave
}
