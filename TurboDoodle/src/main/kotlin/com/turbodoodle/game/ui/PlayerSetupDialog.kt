/*
 * Copyright (c) 2026 Jens Köhler <jens+turbodoodle@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package com.turbodoodle.game.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.turbodoodle.game.R
import com.turbodoodle.game.game.*

@Composable
internal fun PlayerSetupDialog(initial: PlayerSetup, onConfirm: (PlayerSetup) -> Unit, onDismiss: () -> Unit) {
    val defaults = List(MAX_PLAYERS) { stringResource(R.string.player_number, it + 1) }
    var count by rememberSaveable { mutableIntStateOf(initial.count) }
    var names by rememberSaveable {
        mutableStateOf(initial.names.mapIndexed { index, name -> name.ifBlank { defaults[index] } })
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.player_setup_title)) },
        text = {
            Column(
                Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(stringResource(R.string.player_setup_hint))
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
                repeat(count) { index ->
                    OutlinedTextField(
                        value = names[index],
                        onValueChange = { value ->
                            names = names.mapIndexed { slot, name ->
                                if (slot == index) value.take(MAX_PLAYER_NAME_LENGTH) else name
                            }
                        },
                        label = { Text(stringResource(R.string.player_number, index + 1)) },
                        singleLine = true,
                        isError = names[index].isBlank(),
                        modifier = Modifier.fillMaxWidth().testTag("player_name_$index"),
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onConfirm(PlayerSetup(count, names.map(String::trim))) },
                enabled = names.take(count).all { it.isNotBlank() },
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
internal fun PlayerScores(state: GameState) {
    Text(stringResource(R.string.player_scores), style = MaterialTheme.typography.titleLarge)
    state.players.indices
        .sortedByDescending { index -> state.resultsForPlayer(index).sumOf { it.points } }
        .forEach { index ->
            Surface(
                Modifier.fillMaxWidth().testTag("player_score_$index"),
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.secondaryContainer,
            ) {
                Row(Modifier.padding(16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(state.players[index], Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                    Text(
                        stringResource(R.string.points_label, state.resultsForPlayer(index).sumOf { it.points }),
                        style = MaterialTheme.typography.titleMedium,
                    )
                }
            }
        }
}
