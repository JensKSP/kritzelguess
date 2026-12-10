/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.text.input.KeyboardType
import de.koehlerspeyer.games.kritzelguess.R
import de.koehlerspeyer.games.kritzelguess.data.MAX_PLAYER_AGE

@Composable
internal fun AgeInputDialog(onDismiss: () -> Unit, onConfirm: (Int) -> Unit) {
    var input by rememberSaveable { mutableStateOf("") }
    val age = input.toIntOrNull()?.takeIf { it in 0..MAX_PLAYER_AGE }
    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.testTag("age_check"),
        title = { Text(stringResource(R.string.age_check_title)) },
        text = {
            Column {
                Text(stringResource(R.string.age_check_body))
                OutlinedTextField(
                    value = input,
                    onValueChange = { value -> if (value.length <= 3 && value.all { it.isDigit() }) input = value },
                    label = { Text(stringResource(R.string.age_check_age)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.testTag("age_check_age"),
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = { age?.let(onConfirm) },
                enabled = age != null,
                modifier = Modifier.testTag("age_check_confirm"),
            ) {
                Text(stringResource(R.string.age_check_continue))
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
            GateStep.UNAVAILABLE -> R.string.feature_unavailable_body
            GateStep.AGE_INPUT,
            GateStep.RULES -> error("An input dialog is not an age status")
        }
    val title =
        if (step == GateStep.UNAVAILABLE) {
            R.string.feature_unavailable_title
        } else {
            R.string.age_check_status_title
        }
    AlertDialog(
        onDismissRequest = onDismiss,
        modifier =
            Modifier.testTag(
                if (step == GateStep.UNAVAILABLE) "feature_unavailable" else "age_status_${step.name.lowercase()}",
            ),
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
            if (step != GateStep.CHECKING && step != GateStep.UNAVAILABLE) {
                TextButton(onClick = onRetry, modifier = Modifier.testTag("age_check_retry")) {
                    Text(stringResource(R.string.age_check_retry))
                }
            } else if (step == GateStep.UNAVAILABLE) {
                TextButton(onClick = onDismiss) { Text(stringResource(R.string.close)) }
            }
        },
        dismissButton = {
            if (step != GateStep.UNAVAILABLE) {
                TextButton(onClick = onDismiss) { Text(stringResource(R.string.mp_cancel)) }
            }
        },
    )
}

@Composable
internal fun FeatureGateDialogs(
    step: GateStep?,
    onDismiss: () -> Unit,
    onRetry: () -> Unit,
    onAge: (Int) -> Unit,
    onRules: () -> Unit,
) {
    when (step) {
        GateStep.AGE_INPUT -> AgeInputDialog(onDismiss = onDismiss, onConfirm = onAge)
        GateStep.RULES -> PlayTogetherRulesDialog(onDismiss = onDismiss, onAccept = onRules)
        null -> Unit
        GateStep.CHECKING,
        GateStep.UNAVAILABLE,
        GateStep.VERIFY_PLAY,
        GateStep.PARENT_APPROVAL,
        GateStep.RETRY -> AgeStatusDialog(step = step, onDismiss = onDismiss, onRetry = onRetry)
    }
}
