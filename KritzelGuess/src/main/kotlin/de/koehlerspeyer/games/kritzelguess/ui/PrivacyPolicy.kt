/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PrivacyTip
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

@Composable
internal fun PrivacyPolicyButton(modifier: Modifier = Modifier) {
    var isOpen by rememberSaveable { mutableStateOf(false) }
    AboutLinkButton(
        icon = Icons.Rounded.PrivacyTip,
        label = stringResource(R.string.privacy_title),
        onClick = { isOpen = true },
        modifier = modifier.testTag("privacy_button"),
    )
    if (isOpen) {
        AlertDialog(
            onDismissRequest = { isOpen = false },
            title = { Text(stringResource(R.string.privacy_title)) },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState()).testTag("privacy_policy")) {
                    Text(stringResource(R.string.privacy_policy))
                }
            },
            confirmButton = {
                TextButton(onClick = { isOpen = false }) { Text(stringResource(R.string.close)) }
            },
        )
    }
}
