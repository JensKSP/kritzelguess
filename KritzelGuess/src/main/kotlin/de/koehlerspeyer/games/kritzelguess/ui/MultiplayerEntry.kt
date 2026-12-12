/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewmodel.compose.viewModel

/** Retain a live session across configuration changes, but never restore its Google grant from disk. */
internal class MultiplayerEntrySession : ViewModel() {
    var hasPassedCheck by mutableStateOf(false)
}

internal data class MultiplayerEntry(val isVisible: Boolean, val request: () -> Unit, val leave: () -> Unit)

@Composable
internal fun rememberMultiplayerEntry(
    isProfileConfirmed: Boolean,
    session: MultiplayerEntrySession = viewModel { MultiplayerEntrySession() },
): MultiplayerEntry {
    var isRequested by rememberSaveable { mutableStateOf(false) }
    val gate =
        rememberFeatureGate(GatedFeature.PLAY_TOGETHER) {
            session.hasPassedCheck = true
            isRequested = true
        }
    LaunchedEffect(key1 = isRequested, key2 = session.hasPassedCheck) {
        if (isRequested && !session.hasPassedCheck) {
            // Restored visibility is only a request. Recheck Google before composing the route or opening its session.
            isRequested = false
            gate.request()
        }
    }
    return MultiplayerEntry(
        // A request restored from before the profile existed waits behind the first-start page.
        isVisible = isRequested && session.hasPassedCheck && isProfileConfirmed,
        request = gate.request,
        leave = {
            isRequested = false
            session.hasPassedCheck = false
        },
    )
}
