/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import de.koehlerspeyer.games.kritzelguess.R
import de.koehlerspeyer.games.kritzelguess.game.MAX_PLAYERS
import de.koehlerspeyer.games.kritzelguess.game.MAX_PLAYER_NAME_LENGTH
import de.koehlerspeyer.games.kritzelguess.game.PlayerSetup

@Composable
internal fun PlayerSetupDialog(
    initial: PlayerSetup,
    solo: Boolean,
    onConfirm: (PlayerSetup) -> Unit,
    onDismiss: () -> Unit,
) {
    val defaults = List(MAX_PLAYERS) { stringResource(R.string.player_number, it + 1) }
    var count by rememberSaveable { mutableIntStateOf(if (solo) 1 else initial.count) }
    val names =
        List(MAX_PLAYERS) { index ->
            rememberSaveable(stateSaver = TextFieldValue.Saver) {
                mutableStateOf(TextFieldValue(initial.names[index].ifBlank { defaults[index] }))
            }
        }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.player_setup_title)) },
        text = {
            Column(
                Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    stringResource(if (solo) R.string.solo_setup_hint else R.string.player_setup_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (!solo) {
                    Text(stringResource(R.string.player_count), style = MaterialTheme.typography.titleSmall)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        for (number in 1..MAX_PLAYERS) {
                            FilterChip(
                                selected = count == number,
                                onClick = { count = number },
                                label = { Text(number.toString()) },
                                modifier = Modifier.weight(1f).testTag("player_count_$number"),
                            )
                        }
                    }
                }
                repeat(count) { index ->
                    PlayerNameField(
                        value = names[index].value,
                        index = index,
                        onValueChange = { names[index].value = it },
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onConfirm(PlayerSetup(count, names.map { it.value.text.trim() })) },
                enabled = names.take(count).all { it.value.text.isNotBlank() },
                modifier = Modifier.testTag("confirm_players"),
            ) {
                Text(stringResource(R.string.confirm_players))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel_player_setup)) }
        },
    )
}

@Composable
private fun PlayerNameField(value: TextFieldValue, index: Int, onValueChange: (TextFieldValue) -> Unit) {
    var isFocused by remember { mutableStateOf(false) }
    LaunchedEffect(isFocused) {
        if (isFocused) onValueChange(value.copy(selection = TextRange(start = 0, end = value.text.length)))
    }
    OutlinedTextField(
        value = value,
        onValueChange = { updated ->
            onValueChange(updated.copy(text = updated.text.take(MAX_PLAYER_NAME_LENGTH)))
        },
        label = { Text(stringResource(R.string.player_number, index + 1)) },
        singleLine = true,
        isError = value.text.isBlank(),
        modifier = Modifier.fillMaxWidth().testTag("player_name_$index").onFocusChanged { isFocused = it.isFocused },
    )
}
