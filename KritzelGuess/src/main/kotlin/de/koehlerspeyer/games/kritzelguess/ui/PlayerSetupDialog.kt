/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import de.koehlerspeyer.games.kritzelguess.R
import de.koehlerspeyer.games.kritzelguess.data.PlayerProfile
import de.koehlerspeyer.games.kritzelguess.game.GameMode
import de.koehlerspeyer.games.kritzelguess.game.MAX_GUESTS
import de.koehlerspeyer.games.kritzelguess.game.MAX_PLAYERS
import de.koehlerspeyer.games.kritzelguess.game.MIN_TURN_PLAYERS
import de.koehlerspeyer.games.kritzelguess.game.PlayerSetup
import de.koehlerspeyer.games.kritzelguess.game.limitPlayerName

/**
 * Asks for the difficulty and, to take turns, for the players. Player 1 always plays under their profile, and one to
 * three guests join on the same device.
 */
@Composable
internal fun PlayerSetupDialog(
    initial: PlayerSetup,
    playerOne: PlayerProfile,
    game: LocalGameChoice,
    onConfirm: (PlayerSetup, GameMode) -> Unit,
    onDismiss: () -> Unit,
) {
    val isSolo = game.game != QuickGame.TURNS
    val window = LocalWindowInfo.current.containerDpSize
    val isWide = !isSolo && window.isWideDialogWindow
    var mode by rememberSaveable { mutableStateOf(game.mode) }
    // Guests are players 2–4.
    val defaults = List(MAX_GUESTS) { stringResource(R.string.player_number, it + 2) }
    var count by rememberSaveable {
        mutableIntStateOf(if (isSolo) 1 else initial.count.coerceAtLeast(MIN_TURN_PLAYERS))
    }
    val guests =
        List(MAX_GUESTS) { index ->
            rememberSaveable(stateSaver = TextFieldValue.Saver) {
                mutableStateOf(TextFieldValue(initial.guests[index].ifBlank { defaults[index] }))
            }
        }
    val isComplete = guests.take(count - 1).all { it.value.text.isNotBlank() }
    DoodleDialog(
        title = stringResource(game.game.title),
        onDismiss = onDismiss,
        parts =
            DialogParts(
                maxWidth = if (isWide) 760.dp else DialogWidth,
                buttons = {
                    DialogButtons(
                        confirm =
                            DialogAction(
                                text = stringResource(R.string.help_next),
                                onClick = { onConfirm(PlayerSetup(count, guests.map { it.value.text.trim() }), mode) },
                                tag = if (isSolo) "confirm_difficulty" else "confirm_players",
                                isEnabled = game.isReady && isComplete,
                            ),
                        dismiss =
                            DialogAction(text = stringResource(R.string.cancel_player_setup), onClick = onDismiss),
                    )
                },
            ),
    ) {
        val difficulty: @Composable (Modifier) -> Unit = { item ->
            Column(item, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                DifficultySelector(game.game.format, mode) { mode = it }
                ModeDescription(mode, game.timePercent)
            }
        }
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (isSolo) {
                difficulty(Modifier.fillMaxWidth())
                SoloRules(game.game)
            } else {
                AdaptiveSetupGroup(isWide) { item ->
                    difficulty(item)
                    Column(item, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        PlayerCount(count) { count = it }
                        PlayerOneRow(playerOne)
                    }
                }
                GuestNames(count = count, guests = guests, isWide = isWide)
            }
        }
    }
}

@Composable
private fun SoloRules(game: QuickGame) {
    val rules = if (game == QuickGame.STREAK) R.string.streak_rules else game.hint
    Text(stringResource(rules), style = MaterialTheme.typography.bodyMedium)
}

@Composable
private fun GuestNames(count: Int, guests: List<MutableState<TextFieldValue>>, isWide: Boolean) {
    Text(stringResource(R.string.player_setup_hint), style = MaterialTheme.typography.bodySmall)
    AdaptiveSetupGroup(isWide) { item ->
        repeat(count - 1) { guest ->
            PlayerNameField(
                value = guests[guest].value,
                index = guest + 1,
                onValueChange = { guests[guest].value = it },
                modifier = item,
            )
        }
    }
}

@Composable
private fun AdaptiveSetupGroup(isWide: Boolean, content: @Composable (Modifier) -> Unit) {
    if (isWide) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(20.dp)) {
            content(Modifier.weight(1f))
        }
    } else {
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            content(Modifier.fillMaxWidth())
        }
    }
}

@Composable
private fun PlayerCount(count: Int, onCount: (Int) -> Unit) {
    Column {
        Text(stringResource(R.string.player_count), style = MaterialTheme.typography.titleSmall)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            for (number in MIN_TURN_PLAYERS..MAX_PLAYERS) {
                FilterChip(
                    selected = count == number,
                    onClick = { onCount(number) },
                    label = { Text(number.toString(), Modifier.fillMaxWidth(), textAlign = TextAlign.Center) },
                    modifier = Modifier.weight(1f).testTag("player_count_$number"),
                )
            }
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
        SymbolAvatar(name = name, seat = 0, symbol = profile.symbol, status = null, size = 40.dp)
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
private fun PlayerNameField(
    value: TextFieldValue,
    index: Int,
    onValueChange: (TextFieldValue) -> Unit,
    modifier: Modifier,
) {
    var isFocused by remember { mutableStateOf(false) }
    LaunchedEffect(isFocused) {
        if (isFocused) onValueChange(value.copy(selection = TextRange(start = 0, end = value.text.length)))
    }
    OutlinedTextField(
        value = value,
        onValueChange = { updated ->
            onValueChange(updated.copy(text = limitPlayerName(updated.text)))
        },
        label = { Text(stringResource(R.string.player_number, index + 1)) },
        singleLine = true,
        isError = value.text.isBlank(),
        modifier = modifier.testTag("player_name_$index").onFocusChanged { isFocused = it.isFocused },
    )
}
