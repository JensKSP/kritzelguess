/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import de.koehlerspeyer.games.kritzelguess.R
import de.koehlerspeyer.games.kritzelguess.data.PlayerProfile
import de.koehlerspeyer.games.kritzelguess.game.MAX_GUESTS
import de.koehlerspeyer.games.kritzelguess.game.MAX_PLAYERS
import de.koehlerspeyer.games.kritzelguess.game.MAX_PLAYER_NAME_LENGTH
import de.koehlerspeyer.games.kritzelguess.game.PlayerSetup

/** Player 1 always plays under their profile; up to three guests take turns on the same device. */
@Composable
internal fun PlayerSetupDialog(
    initial: PlayerSetup,
    playerOne: PlayerProfile,
    onConfirm: (PlayerSetup) -> Unit,
    onDismiss: () -> Unit,
) {
    // Guests are players 2–4.
    val defaults = List(MAX_GUESTS) { stringResource(R.string.player_number, it + 2) }
    var count by rememberSaveable { mutableIntStateOf(initial.count) }
    val guests =
        List(MAX_GUESTS) { index ->
            rememberSaveable(stateSaver = TextFieldValue.Saver) {
                mutableStateOf(TextFieldValue(initial.guests[index].ifBlank { defaults[index] }))
            }
        }
    val isComplete = guests.take(count - 1).all { it.value.text.isNotBlank() }
    DoodleDialog(
        title = stringResource(R.string.player_setup_title),
        onDismiss = onDismiss,
        parts =
            DialogParts(
                icon = { DialogIcon(Icons.Rounded.Groups) },
                buttons = {
                    DialogButtons(
                        confirm =
                            DialogAction(
                                text = stringResource(R.string.confirm_players),
                                onClick = { onConfirm(PlayerSetup(count, guests.map { it.value.text.trim() })) },
                                tag = "confirm_players",
                                isEnabled = isComplete,
                            ),
                        dismiss =
                            DialogAction(text = stringResource(R.string.cancel_player_setup), onClick = onDismiss),
                    )
                },
            ),
    ) {
        Text(
            stringResource(R.string.player_setup_hint),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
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
        PlayerOneRow(playerOne)
        repeat(count - 1) { guest ->
            PlayerNameField(
                value = guests[guest].value,
                index = guest + 1,
                onValueChange = { guests[guest].value = it },
            )
        }
    }
}

// Player 1 is shown, not edited: the profile on Home changes it.
@Composable
private fun PlayerOneRow(profile: PlayerProfile) {
    val name = profile.displayName()
    Row(
        // One node for TalkBack: "Mia (you)" with the symbol beside it.
        Modifier.fillMaxWidth().semantics(mergeDescendants = true) {}.testTag("player_profile"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        PlayerAvatar(name = name, seat = 0, symbol = profile.symbol, status = null, size = 40.dp)
        Text(
            text = stringResource(R.string.mp_you_name, name),
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.titleMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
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
