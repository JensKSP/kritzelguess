/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import de.koehlerspeyer.games.kritzelguess.R

@Composable
private fun ParentPermissionDialog(onDismiss: () -> Unit, onParents: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.testTag("parent_permission_required"),
        title = { Text(stringResource(R.string.parent_required_title)) },
        text = { Text(stringResource(R.string.parent_required_body)) },
        confirmButton = {
            TextButton(onClick = onParents, modifier = Modifier.testTag("open_parent_controls")) {
                Text(stringResource(R.string.parent_open))
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.mp_cancel)) } },
    )
}

@Composable
internal fun PlayTogetherRulesDialog(onDismiss: () -> Unit, onAccept: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.testTag("play_together_rules"),
        title = { Text(stringResource(R.string.play_together_rules_title)) },
        text = {
            Text(stringResource(R.string.play_together_rules_body), Modifier.verticalScroll(rememberScrollState()))
        },
        confirmButton = {
            TextButton(onClick = onAccept, modifier = Modifier.testTag("play_together_rules_accept")) {
                Text(stringResource(R.string.play_together_rules_accept))
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.mp_cancel)) } },
    )
}

@Composable
internal fun AgeStatusDialog(step: GateStep, onDismiss: () -> Unit, onRetry: () -> Unit) {
    val body =
        when (step) {
            GateStep.CHECKING -> R.string.age_check_checking
            GateStep.VERIFY_PLAY -> R.string.age_check_verify_play
            GateStep.PARENT_APPROVAL -> R.string.age_check_parent_approval
            GateStep.RETRY -> R.string.age_check_retry_body
            GateStep.PARENTS_REQUIRED,
            GateStep.PARENT_SETTINGS,
            GateStep.RULES -> error("An input dialog is not an age status")
        }
    val title = R.string.age_check_status_title
    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.testTag("age_status_${step.name.lowercase()}"),
        title = { Text(stringResource(title)) },
        text = {
            Column {
                Text(stringResource(body))
                if (step == GateStep.CHECKING) {
                    CircularProgressIndicator()
                }
            }
        },
        confirmButton = {
            if (step != GateStep.CHECKING) {
                TextButton(onClick = onRetry, modifier = Modifier.testTag("age_check_retry")) {
                    Text(stringResource(R.string.age_check_retry))
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.mp_cancel)) }
        },
    )
}

@Composable
internal fun FeatureGateDialogs(
    step: GateStep?,
    onDismiss: () -> Unit,
    onRetry: () -> Unit,
    onParents: () -> Unit,
    onRules: () -> Unit,
) {
    when (step) {
        GateStep.PARENTS_REQUIRED -> ParentPermissionDialog(onDismiss = onDismiss, onParents = onParents)
        GateStep.PARENT_SETTINGS -> ParentControlsDialog(onClose = onRetry)
        GateStep.RULES -> PlayTogetherRulesDialog(onDismiss = onDismiss, onAccept = onRules)
        null -> Unit
        GateStep.CHECKING,
        GateStep.VERIFY_PLAY,
        GateStep.PARENT_APPROVAL,
        GateStep.RETRY -> AgeStatusDialog(step = step, onDismiss = onDismiss, onRetry = onRetry)
    }
}
