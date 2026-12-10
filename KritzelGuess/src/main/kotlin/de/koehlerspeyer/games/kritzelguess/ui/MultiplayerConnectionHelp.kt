/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.unit.dp
import de.koehlerspeyer.games.kritzelguess.R

/** Available before permissions are granted, as well as from the lobby and general help. */
@Composable
internal fun MultiplayerConnectionHelp(compact: Boolean = false) {
    var isOpen by rememberSaveable { mutableStateOf(false) }
    if (compact) {
        IconButton(onClick = { isOpen = true }, modifier = Modifier.testTag("multiplayer_help")) {
            Icon(Icons.Rounded.Info, stringResource(R.string.mp_help_label))
        }
    } else {
        TextButton(onClick = { isOpen = true }, modifier = Modifier.testTag("multiplayer_help")) {
            Text(stringResource(R.string.mp_help_label))
        }
    }
    if (isOpen) {
        AlertDialog(
            onDismissRequest = { isOpen = false },
            modifier = Modifier.testTag("multiplayer_help_dialog"),
            title = { Text(stringResource(R.string.mp_help_title)) },
            text = {
                Column(
                    Modifier.verticalScroll(rememberScrollState()).testTag("multiplayer_help_content"),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    listOf(
                            R.string.mp_help_nearby_title to R.string.mp_help_nearby,
                            R.string.mp_help_radio_title to R.string.mp_help_radio,
                            R.string.mp_help_join_title to R.string.mp_help_join,
                            R.string.mp_help_permissions_title to R.string.mp_help_permissions,
                            R.string.mp_help_trouble_title to R.string.mp_help_trouble,
                        )
                        .forEach { (title, body) ->
                            Text(stringResource(title), style = MaterialTheme.typography.titleSmall)
                            Text(stringResource(body), style = MaterialTheme.typography.bodyMedium)
                        }
                }
            },
            confirmButton = {
                TextButton(onClick = { isOpen = false }, modifier = Modifier.testTag("multiplayer_help_close")) {
                    Text(stringResource(R.string.close))
                }
            },
        )
    }
}
