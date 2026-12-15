/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.HourglassEmpty
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material.icons.rounded.WifiTethering
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import de.koehlerspeyer.games.kritzelguess.R
import de.koehlerspeyer.games.kritzelguess.game.multiplayer.MultiplayerLimits
import de.koehlerspeyer.games.kritzelguess.game.multiplayer.MultiplayerUiState
import de.koehlerspeyer.games.kritzelguess.game.multiplayer.canStart
import de.koehlerspeyer.games.kritzelguess.multiplayer.LobbyRole
import de.koehlerspeyer.games.kritzelguess.multiplayer.MultiplayerLobbyState

/**
 * Alone: your name, your lobby and the lobbies nearby. Joining: a short wait. In a group: the seats, the rules and one
 * main action (Start for the host, Ready for guests).
 */
@Composable
internal fun MultiplayerLobbyScreen(
    lobby: MultiplayerLobbyState,
    state: MultiplayerUiState,
    actions: MultiplayerLobbyActions,
) {
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val isWide = maxWidth >= 840.dp && maxWidth > maxHeight
        FillingScrollColumn(
            Modifier.fillMaxSize().testTag("multiplayer_lobby"),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.Top,
        ) {
            Column(
                Modifier.widthIn(max = if (isWide) 1040.dp else 600.dp).fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(CARD_GAP),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Bunting(Modifier.widthIn(max = 480.dp).align(Alignment.CenterHorizontally), scale = SLIM_BUNTING)
                    MultiplayerTopBar(
                        title = stringResource(R.string.mp_play_together),
                        onLeave = actions.leave,
                        help = { MultiplayerConnectionHelp(compact = true) },
                        hint = { LocalPlayHint() },
                    )
                }
                state.notice?.let { resource ->
                    StatusPill(
                        Icons.Rounded.Warning,
                        stringResource(resource),
                        color = MaterialTheme.colorScheme.errorContainer,
                    )
                }
                LobbyContent(lobby = lobby, state = state, actions = actions, isWide = isWide)
            }
        }
    }
}

@Composable
private fun LobbyContent(
    lobby: MultiplayerLobbyState,
    state: MultiplayerUiState,
    actions: MultiplayerLobbyActions,
    isWide: Boolean,
) {
    var isSettingsShown by rememberSaveable { mutableStateOf(false) }
    when (lobby.role) {
        LobbyRole.CLOSED,
        LobbyRole.ALONE -> TwoPanes(isWide, { ProfileCard(lobby) }) { NearbyCard(lobby, actions) }
        LobbyRole.JOINING -> JoiningCard(actions.cancelJoin)
        LobbyRole.HOST,
        LobbyRole.GUEST ->
            TwoPanes(isWide, { SeatsCard(lobby, state, actions) }) {
                RulesSummary(state.settings, onEdit = { isSettingsShown = true }.takeIf { lobby.isHost })
                LobbyMainAction(lobby, state, actions)
            }
    }
    if (isSettingsShown && lobby.isHost) {
        SettingsDialog(settings = state.settings, onSettings = actions.settings) { isSettingsShown = false }
    }
}

@Composable
private fun TwoPanes(
    isWide: Boolean,
    first: @Composable ColumnScope.() -> Unit,
    second: @Composable ColumnScope.() -> Unit,
) {
    if (isWide) {
        Row(horizontalArrangement = Arrangement.spacedBy(20.dp)) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(CARD_GAP), content = first)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(CARD_GAP), content = second)
        }
    } else {
        Column(verticalArrangement = Arrangement.spacedBy(CARD_GAP)) {
            first()
            second()
        }
    }
}

@Composable
private fun LocalPlayHint() {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Icon(
            imageVector = Icons.Rounded.WifiTethering,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(16.dp),
        )
        Text(
            stringResource(R.string.mp_local_hint),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun JoiningCard(onCancel: () -> Unit) {
    StickerCard(Modifier.fillMaxWidth()) {
        Column(
            Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            DirndlDancer(height = 72.dp)
            Text(stringResource(R.string.mp_joining), style = MaterialTheme.typography.titleMedium)
            Text(
                stringResource(R.string.mp_joining_hint),
                style = MaterialTheme.typography.bodyMedium,
                textAlign = TextAlign.Center,
            )
            // Nobody else is asked on this side, so the way back stays here.
            OutlinedButton(
                onClick = onCancel,
                modifier = Modifier.heightIn(min = 48.dp).testTag("multiplayer_join_cancel"),
                border = inkBorder(),
            ) {
                Text(stringResource(R.string.mp_cancel))
            }
        }
    }
}

/** Start for the host once everyone is ready; a Ready toggle for guests. The reason for waiting sits above. */
@Composable
internal fun LobbyMainAction(
    lobby: MultiplayerLobbyState,
    state: MultiplayerUiState,
    actions: MultiplayerLobbyActions,
) {
    Column(
        Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        if (lobby.isHost) {
            HostStart(lobby, state, actions.start)
        } else {
            GuestReady(
                isReady = lobby.selfId in state.ready,
                isCompatible = lobby.selfId !in state.incompatible,
                onReady = actions.ready,
            )
        }
    }
}

@Composable
private fun HostStart(lobby: MultiplayerLobbyState, state: MultiplayerUiState, onStart: () -> Unit) {
    val hasPlayers = lobby.players.size >= MultiplayerLimits.MIN_PLAYERS
    val isStartAllowed = state.canStart(lobby)
    if (isStartAllowed) {
        StatusPill(
            Icons.Rounded.CheckCircle,
            stringResource(R.string.mp_everyone_ready),
            color = MaterialTheme.colorScheme.primaryContainer,
        )
    } else if (state.incompatible.isEmpty()) {
        StatusPill(
            Icons.Rounded.HourglassEmpty,
            stringResource(if (hasPlayers) R.string.mp_wait_ready else R.string.mp_wait_players),
        )
    }
    Button(
        onClick = onStart,
        enabled = isStartAllowed,
        modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp).testTag("multiplayer_start"),
    ) {
        Icon(Icons.Rounded.PlayArrow, contentDescription = null)
        Text(
            stringResource(R.string.mp_start),
            Modifier.padding(start = 8.dp),
            style = MaterialTheme.typography.titleMedium,
        )
    }
}

@Composable
private fun GuestReady(isReady: Boolean, isCompatible: Boolean, onReady: () -> Unit) {
    if (isReady && isCompatible) {
        StatusPill(
            Icons.Rounded.Check,
            stringResource(R.string.mp_wait_start),
            color = MaterialTheme.colorScheme.primaryContainer,
        )
        OutlinedButton(
            onClick = onReady,
            modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp).testTag("multiplayer_ready"),
            border = inkBorder(),
        ) {
            Text(stringResource(R.string.mp_mark_not_ready))
        }
    } else {
        Button(
            enabled = isCompatible,
            onClick = onReady,
            modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp).testTag("multiplayer_ready"),
        ) {
            Icon(Icons.Rounded.Check, contentDescription = null)
            Text(
                stringResource(R.string.mp_mark_ready),
                Modifier.padding(start = 8.dp),
                style = MaterialTheme.typography.titleMedium,
            )
        }
    }
}

// A full lobby with its rules and main action fits a phone such as the Galaxy S25 without scrolling.
private val CARD_GAP = 12.dp
private const val SLIM_BUNTING = 0.55f
