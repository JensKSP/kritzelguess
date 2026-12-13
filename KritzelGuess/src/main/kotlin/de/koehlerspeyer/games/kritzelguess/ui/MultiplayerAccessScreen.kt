/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import de.koehlerspeyer.games.kritzelguess.R

/** Occupies the multiplayer destination while Google access is checked or blocked; no lobby is opened. */
@Composable
internal fun MultiplayerAccessScreen(step: GateStep, onDismiss: () -> Unit, onRetry: () -> Unit) {
    val copy = step.accessCopy()
    CountOpenDialog()
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        Surface(Modifier.fillMaxSize().testTag("multiplayer_access").safeDrawingPadding()) {
            MultiplayerMessagePane(
                icon = Icons.Rounded.Lock,
                title =
                    stringResource(
                        if (step == GateStep.CHECKING) R.string.mp_play_together else R.string.mp_access_title,
                    ),
                body = stringResource(copy.body),
                isProblem = step != GateStep.CHECKING,
            ) {
                if (step == GateStep.CHECKING) {
                    CircularProgressIndicator(Modifier.testTag("age_status_checking"))
                } else {
                    Text(
                        stringResource(R.string.mp_access_local),
                        Modifier.testTag("age_status_${step.name.lowercase()}"),
                        style = MaterialTheme.typography.bodySmall,
                    )
                    Text(
                        stringResource(R.string.mp_access_parent_help),
                        modifier = Modifier.testTag("multiplayer_access_parent_help").semantics { heading() },
                        style = MaterialTheme.typography.titleMedium,
                    )
                    copy.help?.let { Text(stringResource(it), style = MaterialTheme.typography.bodyMedium) }
                    Button(
                        onClick = onRetry,
                        modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp).testTag("age_check_retry"),
                    ) {
                        Text(stringResource(R.string.age_check_retry))
                    }
                }
                TextButton(onClick = onDismiss, modifier = Modifier.testTag("multiplayer_access_back")) {
                    Text(stringResource(R.string.back))
                }
            }
        }
    }
}

private data class MultiplayerAccessCopy(val body: Int, val help: Int? = null)

private fun GateStep.accessCopy(): MultiplayerAccessCopy =
    when (this) {
        GateStep.CHECKING -> MultiplayerAccessCopy(R.string.mp_access_checking)
        GateStep.UNDERAGE ->
            MultiplayerAccessCopy(body = R.string.mp_access_underage, help = R.string.mp_access_underage_help)
        GateStep.VERIFY_PLAY ->
            MultiplayerAccessCopy(body = R.string.mp_access_verify, help = R.string.mp_access_verify_help)
        GateStep.PARENT_APPROVAL ->
            MultiplayerAccessCopy(body = R.string.mp_access_approval, help = R.string.mp_access_approval_help)
        GateStep.RETRY -> MultiplayerAccessCopy(body = R.string.mp_access_retry, help = R.string.mp_access_retry_help)
        GateStep.RULES -> error("Rules have their own acceptance dialog")
    }
