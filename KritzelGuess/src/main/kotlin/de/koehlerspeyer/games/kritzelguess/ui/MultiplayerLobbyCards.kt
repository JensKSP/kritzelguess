/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Login
import androidx.compose.material.icons.rounded.Brush
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.WifiTethering
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import de.koehlerspeyer.games.kritzelguess.R
import de.koehlerspeyer.games.kritzelguess.game.MAX_PLAYER_NAME_LENGTH
import de.koehlerspeyer.games.kritzelguess.multiplayer.DiscoveredLobby
import de.koehlerspeyer.games.kritzelguess.multiplayer.LobbyNames
import de.koehlerspeyer.games.kritzelguess.multiplayer.LobbyPlayer
import de.koehlerspeyer.games.kritzelguess.multiplayer.MultiplayerLobbyState
import de.koehlerspeyer.games.kritzelguess.multiplayer.NearbyLimits

@Composable
internal fun ProfileCard(lobby: MultiplayerLobbyState, actions: MultiplayerLobbyActions) {
    // The field keeps its own text: echoing the session's name back a frame later let the keyboard restore
    // the previous name. A blank field keeps the last saved name, so the field may be cleared while typing.
    var name by rememberSaveable { mutableStateOf(lobby.nickname) }
    var isPickingSymbol by rememberSaveable { mutableStateOf(false) }
    // On first entry the card can appear before the session has loaded the saved name.
    LaunchedEffect(lobby.nickname) { if (name.isEmpty() && lobby.nickname.isNotEmpty()) name = lobby.nickname }
    StickerCard(Modifier.fillMaxWidth()) {
        ProfileHeader(lobby) { isPickingSymbol = true }
        OutlinedTextField(
            value = name,
            onValueChange = { typed ->
                name = typed.take(MAX_PLAYER_NAME_LENGTH)
                actions.nickname(name)
            },
            label = { Text(stringResource(R.string.mp_nickname)) },
            leadingIcon = { Icon(Icons.Rounded.Person, contentDescription = null) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
            modifier = Modifier.fillMaxWidth().testTag("multiplayer_nickname"),
        )
        // Nearby players find this device under the player's name; the pill shows how it reads to them.
        StatusPill(
            icon = Icons.Rounded.Home,
            text = stringResource(R.string.mp_lobby_of, lobby.nickname),
            modifier = Modifier.testTag("multiplayer_lobby_name"),
        )
    }
    if (isPickingSymbol) {
        SymbolDialog(
            lobby = lobby,
            seat = 0,
            onPick = { symbol ->
                actions.symbol(symbol)
                isPickingSymbol = false
            },
            onDismiss = { isPickingSymbol = false },
        )
    }
}

// The player's own symbol and name heading; tapping the symbol or the button opens the symbol picker.
@Composable
private fun ProfileHeader(lobby: MultiplayerLobbyState, onChangeSymbol: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Box(
            Modifier.clip(CircleShape)
                .clickable(onClickLabel = stringResource(R.string.mp_symbol_change), onClick = onChangeSymbol),
        ) {
            PlayerAvatar(name = lobby.nickname, seat = 0, symbol = lobby.ownSymbol, status = null, size = 52.dp)
        }
        Column(Modifier.weight(1f)) {
            Text(stringResource(R.string.mp_you), style = MaterialTheme.typography.titleLarge)
            Text(
                symbolName(lobby.ownSymbol),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        TextButton(
            onClick = onChangeSymbol,
            modifier = Modifier.testTag("multiplayer_symbol_change"),
        ) {
            Icon(Icons.Rounded.Brush, contentDescription = null, modifier = Modifier.size(18.dp))
            Text(stringResource(R.string.mp_change), Modifier.padding(start = 6.dp))
        }
    }
}

@Composable
internal fun NearbyCard(lobby: MultiplayerLobbyState, actions: MultiplayerLobbyActions) {
    StickerCard(Modifier.fillMaxWidth()) {
        SectionTitle(Icons.Rounded.WifiTethering, stringResource(R.string.mp_nearby_lobbies))
        if (lobby.lobbies.isEmpty()) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                // A Schuhplattler keeps dancing until someone opens a lobby nearby.
                Schuhplattler(height = 56.dp)
                Column(Modifier.weight(1f)) {
                    Text(stringResource(R.string.mp_searching), style = MaterialTheme.typography.titleSmall)
                    Text(
                        stringResource(R.string.mp_search_hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
        // Joining uses the lobby's ID; equal titles only get a number so people can tell them apart.
        val titles = LobbyNames.numbered(lobby.lobbies.map { stringResource(R.string.mp_lobby_of, it.name) })
        lobby.lobbies.zip(titles).forEach { (found, title) ->
            NearbyLobbyRow(found, title, isEnabled = lobby.isJoinAllowed) { actions.join(found.id) }
        }
    }
}

@Composable
private fun NearbyLobbyRow(found: DiscoveredLobby, title: String, isEnabled: Boolean, onJoin: () -> Unit) {
    Surface(shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.surfaceContainerLow) {
        Row(
            Modifier.fillMaxWidth().padding(start = 12.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // The host's own avatar, so two lobbies with the same name still look different.
            PlayerAvatar(name = found.name, seat = 0, symbol = found.symbol, status = null, size = 36.dp)
            Text(
                text = title,
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.titleMedium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Button(
                onClick = onJoin,
                enabled = isEnabled,
                modifier = Modifier.heightIn(min = 48.dp).testTag("join_${found.id}"),
                contentPadding = ButtonDefaults.ButtonWithIconContentPadding,
            ) {
                Icon(Icons.AutoMirrored.Rounded.Login, contentDescription = null, modifier = Modifier.size(18.dp))
                Text(stringResource(R.string.mp_join), Modifier.padding(start = 6.dp))
            }
        }
    }
}

@Composable
internal fun SeatsCard(lobby: MultiplayerLobbyState, ready: Set<String>, actions: MultiplayerLobbyActions) {
    var isPickingSymbol by rememberSaveable { mutableStateOf(false) }
    StickerCard(Modifier.fillMaxWidth()) {
        SectionTitle(
            Icons.Rounded.Groups,
            stringResource(R.string.mp_lobby_of, lobby.lobbyName),
            trailing = stringResource(R.string.mp_player_count, lobby.players.size, NearbyLimits.MAX_PLAYERS),
        )
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            lobby.players.forEach { player ->
                SeatRow(lobby = lobby, player = player, ready = ready, actions = actions) { isPickingSymbol = true }
            }
            repeat((NearbyLimits.MAX_PLAYERS - lobby.players.size).coerceAtLeast(0)) { FreeSeat() }
        }
    }
    if (isPickingSymbol && !lobby.isInMatch) {
        SymbolDialog(
            lobby = lobby,
            seat = lobby.players.indexOfFirst { it.id == lobby.selfId }.coerceAtLeast(0),
            onPick = { symbol ->
                actions.symbol(symbol)
                isPickingSymbol = false
            },
            onDismiss = { isPickingSymbol = false },
        )
    }
}

@Composable
private fun SeatRow(
    lobby: MultiplayerLobbyState,
    player: LobbyPlayer,
    ready: Set<String>,
    actions: MultiplayerLobbyActions,
    onPickSymbol: () -> Unit,
) {
    val status = lobbySeatStatus(player, lobby, ready)
    val name =
        if (player.id == lobby.selfId) {
            stringResource(R.string.mp_you_name, player.name)
        } else {
            player.name
        }
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        PlayerAvatar(
            name = player.name,
            seat = lobby.players.indexOf(player),
            symbol = player.symbol,
            status = status,
            size = 40.dp,
        )
        Column(Modifier.weight(1f)) {
            Text(
                text = name,
                style = MaterialTheme.typography.titleMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                stringResource(status.label),
                style = MaterialTheme.typography.labelLarge,
                color = statusTextColor(status),
            )
        }
        if (lobby.isHost && player.id != lobby.selfId) {
            RemoveButton(player.name, Modifier.testTag("kick_${player.id}")) { actions.kick(player.id) }
        } else if (player.id == lobby.selfId && !lobby.isInMatch) {
            IconButton(onClick = onPickSymbol, modifier = Modifier.testTag("multiplayer_symbol_change")) {
                Icon(Icons.Rounded.Brush, contentDescription = stringResource(R.string.mp_symbol_change))
            }
        }
    }
}

@Composable
private fun FreeSeat() {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Surface(
            modifier = Modifier.size(40.dp),
            shape = CircleShape,
            color = MaterialTheme.colorScheme.surfaceContainer,
            border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.outlineVariant),
        ) {}
        Text(
            stringResource(R.string.mp_free_seat),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun statusTextColor(status: SeatStatus) =
    when (status) {
        SeatStatus.READY -> SuccessGreen
        SeatStatus.OFFLINE -> MaterialTheme.colorScheme.error
        SeatStatus.HOST -> MaterialTheme.colorScheme.secondary
        SeatStatus.WAITING,
        SeatStatus.DRAWING,
        SeatStatus.RECOGNIZED,
        SeatStatus.TIMED_OUT,
        SeatStatus.WRITING,
        SeatStatus.NO_RESULT,
        SeatStatus.OUT,
        SeatStatus.LEFT -> MaterialTheme.colorScheme.onSurfaceVariant
    }
