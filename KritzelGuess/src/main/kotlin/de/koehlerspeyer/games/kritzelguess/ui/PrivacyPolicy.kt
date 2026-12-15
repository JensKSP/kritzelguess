/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui

import android.widget.Toast
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PrivacyTip
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.Text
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
        DoodleDialog(
            title = stringResource(R.string.privacy_title),
            onDismiss = { isOpen = false },
            modifier = Modifier.testTag("privacy_policy"),
            parts =
                DialogParts(
                    icon = { DialogIcon(Icons.Rounded.Shield) },
                    buttons = {
                        DialogButtons(
                            confirm =
                                DialogAction(
                                    text = stringResource(R.string.close),
                                    onClick = { isOpen = false },
                                    tag = "privacy_confirm",
                                ),
                            dismiss =
                                DialogAction(
                                    text = stringResource(R.string.privacy_online),
                                    onClick = {
                                        try {
                                            uriHandler.openUri(url)
                                        } catch (_: IllegalArgumentException) {
                                            Toast.makeText(
                                                    context,
                                                    R.string.privacy_browser_unavailable,
                                                    Toast.LENGTH_SHORT,
                                                )
                                                .show()
                                        }
                                    },
                                    tag = "privacy_cancel",
                                ),
                        )
                    },
                ),
        ) {
            Text(stringResource(R.string.drawings_storage))
            stringResource(R.string.privacy_policy).split("\n\n").forEach { Text(it) }
        }
    }
}
