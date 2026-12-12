/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import de.koehlerspeyer.games.kritzelguess.R

@Composable
internal fun PlayTogetherRulesDialog(onDismiss: () -> Unit, onAccept: () -> Unit) {
    DoodleDialog(
        title = stringResource(R.string.play_together_rules_title),
        onDismiss = onDismiss,
        modifier = Modifier.testTag("play_together_rules"),
        parts =
            DialogParts(
                icon = { DialogIcon(Icons.Rounded.Groups) },
                buttons = {
                    DialogButtons(
                        confirm =
                            DialogAction(
                                text = stringResource(R.string.play_together_rules_accept),
                                onClick = onAccept,
                                tag = "play_together_rules_accept",
                            ),
                        dismiss =
                            DialogAction(
                                text = stringResource(R.string.mp_cancel),
                                onClick = onDismiss,
                                tag = "play_together_rules_cancel",
                            ),
                    )
                },
            ),
    ) {
        Text(stringResource(R.string.play_together_rules_body))
    }
}

@Composable
internal fun AgeStatusDialog(step: GateStep, onDismiss: () -> Unit, onRetry: () -> Unit) {
    val body =
        when (step) {
            GateStep.CHECKING -> R.string.age_check_checking
            GateStep.UNDERAGE -> R.string.mp_access_underage
            GateStep.VERIFY_PLAY -> R.string.age_check_verify_play
            GateStep.PARENT_APPROVAL -> R.string.age_check_parent_approval
            GateStep.RETRY -> R.string.age_check_retry_body
            GateStep.RULES -> error("An input dialog is not an age status")
        }
    val title = R.string.age_check_status_title
    DoodleDialog(
        title = stringResource(title),
        onDismiss = onDismiss,
        modifier = Modifier.testTag("age_status_${step.name.lowercase()}"),
        parts =
            DialogParts(
                icon = { DialogIcon(Icons.Rounded.VerifiedUser) },
                buttons = {
                    if (step == GateStep.CHECKING) {
                        DialogCloseButton(stringResource(R.string.mp_cancel), onDismiss)
                    } else {
                        DialogButtons(
                            confirm =
                                DialogAction(
                                    text = stringResource(R.string.age_check_retry),
                                    onClick = onRetry,
                                    tag = "age_check_retry",
                                ),
                            dismiss =
                                DialogAction(
                                    text = stringResource(R.string.mp_cancel),
                                    onClick = onDismiss,
                                    tag = "age_check_cancel",
                                ),
                        )
                    }
                },
            ),
    ) {
        Text(stringResource(body), Modifier.fillMaxWidth(), textAlign = TextAlign.Center)
        if (step == GateStep.CHECKING) {
            CircularProgressIndicator(Modifier.align(Alignment.CenterHorizontally))
        }
    }
}

@Composable
internal fun FeatureGateDialogs(
    feature: GatedFeature,
    step: GateStep?,
    onDismiss: () -> Unit,
    onRetry: () -> Unit,
    onRules: () -> Unit,
) {
    if (feature == GatedFeature.PLAY_TOGETHER && step != null && step != GateStep.RULES) {
        MultiplayerAccessScreen(step = step, onDismiss = onDismiss, onRetry = onRetry)
        return
    }
    when (step) {
        GateStep.RULES -> PlayTogetherRulesDialog(onDismiss = onDismiss, onAccept = onRules)
        null -> Unit
        GateStep.CHECKING,
        GateStep.VERIFY_PLAY,
        GateStep.UNDERAGE,
        GateStep.PARENT_APPROVAL,
        GateStep.RETRY -> AgeStatusDialog(step = step, onDismiss = onDismiss, onRetry = onRetry)
    }
}
