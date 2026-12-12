/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui

import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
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
        val uriHandler = LocalUriHandler.current
        val context = LocalContext.current
        val url = stringResource(R.string.privacy_web_url)
        AlertDialog(
            onDismissRequest = { isOpen = false },
            title = { Text(stringResource(R.string.privacy_title)) },
            text = {
                Column(
                    Modifier.verticalScroll(rememberScrollState()).testTag("privacy_policy"),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    stringResource(R.string.privacy_policy).split("\n\n").forEach { Text(it) }
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        try {
                            uriHandler.openUri(url)
                        } catch (_: IllegalArgumentException) {
                            Toast.makeText(context, R.string.privacy_browser_unavailable, Toast.LENGTH_SHORT).show()
                        }
                    },
                ) {
                    Text(stringResource(R.string.privacy_online))
                }
            },
            confirmButton = {
                TextButton(onClick = { isOpen = false }) { Text(stringResource(R.string.close)) }
            },
        )
    }
}
