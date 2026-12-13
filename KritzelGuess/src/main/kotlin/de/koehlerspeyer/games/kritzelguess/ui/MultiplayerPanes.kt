/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui

import android.provider.Settings
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material.icons.rounded.Autorenew
import androidx.compose.material.icons.rounded.LinkOff
import androidx.compose.material.icons.rounded.NearMe
import androidx.compose.material.icons.rounded.PersonRemove
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.SentimentDissatisfied
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.TimerOff
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import de.koehlerspeyer.games.kritzelguess.R
import de.koehlerspeyer.games.kritzelguess.game.multiplayer.MultiplayerUiState
import de.koehlerspeyer.games.kritzelguess.multiplayer.LobbyRole
import de.koehlerspeyer.games.kritzelguess.multiplayer.MultiplayerLobbyState
import de.koehlerspeyer.games.kritzelguess.multiplayer.NearbyLimits
import de.koehlerspeyer.games.kritzelguess.multiplayer.NearbyRadioIssue
import de.koehlerspeyer.games.kritzelguess.multiplayer.PlayerSymbol

/**
 * Pops up while the match waits for a lost connection: a ring counts down the reconnect grace, missing players are
 * listed, and the host can remove them to continue sooner. Play resumes on its own.
 */
@Composable
internal fun MultiplayerPauseDialog(
    ui: MultiplayerUiState,
    lobby: MultiplayerLobbyState,
    hostNowMs: Long,
    actions: PauseActions,
    isResuming: Boolean = false,
) {
    val match = ui.match ?: return
    // After a late pause message the host resumes first; this device stays paused, and keeps the popup over the canvas,
    // until the host's pause would have ended, so no stroke begins on a canvas that does not take ink yet.
    val pausedAt = match.pausedAtMs
    if (pausedAt == null && !isResuming) return
    DoodleDialog(
        title = stringResource(if (lobby.isIsolated) R.string.mp_offline_title else R.string.mp_paused_title),
        onDismiss = {},
        parts =
            DialogParts(
                icon = pausedAt?.let { { ReconnectRing(pausedAt = it, hostNowMs = hostNowMs) } },
                dismissal = Dismissal.Never,
                alignment = Alignment.CenterHorizontally,
            ),
    ) {
        val missing =
            match.players.withIndex().filter { it.value.id in lobby.missingPlayerIds && it.value.id != lobby.selfId }
        if (missing.isNotEmpty()) {
            Column(
                Modifier.fillMaxWidth().testTag("multiplayer_missing_players"),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(stringResource(R.string.mp_waiting_for), style = MaterialTheme.typography.labelLarge)
                missing.forEach { (seat, player) ->
                    MissingPlayerRow(
                        name = player.name,
                        seat = seat,
                        symbol = player.symbol,
                        onRemove = { actions.remove(player.id) }.takeIf { lobby.isHost && !lobby.isIsolated },
                        removeTag = "pause_kick_${player.id}",
                    )
                }
            }
        } else if (ui.missingPlayerNames.isNotEmpty()) {
            Text(
                stringResource(R.string.mp_missing_players, ui.missingPlayerNames.joinToString()),
                textAlign = TextAlign.Center,
            )
        }
        PauseOutlook(lobby)
        MultiplayerConnectionHelp()
        LeaveTextButton(actions.leave)
    }
}

/** What the pause popup's buttons do: remove a missing player, as the host, or leave the match. */
internal data class PauseActions(val remove: (String) -> Unit, val leave: () -> Unit)

@Composable
private fun ReconnectRing(pausedAt: Long, hostNowMs: Long) {
    val remainingMs =
        (pausedAt + RECONNECT_GRACE_MS - hostNowMs).coerceIn(minimumValue = 0, maximumValue = RECONNECT_GRACE_MS)
    val seconds = ((remainingMs + MILLIS_PER_SECOND - 1) / MILLIS_PER_SECOND).toInt()
    CountdownRing(seconds, remainingMs / RECONNECT_GRACE_MS.toFloat(), size = 80.dp)
}

@Composable
private fun PauseOutlook(lobby: MultiplayerLobbyState) {
    // What happens next depends on who is missing: a lost host ends the game, a lone host loses.
    val isHostMissing = !lobby.isHost && (lobby.isIsolated || lobby.hostId in lobby.missingPlayerIds)
    val (icon, text) =
        when {
            isHostMissing -> Icons.Rounded.TimerOff to R.string.mp_host_missing
            lobby.isIsolated -> Icons.Rounded.WifiOff to R.string.mp_you_isolated
            else -> Icons.Rounded.Autorenew to R.string.mp_resume_automatic
        }
    StatusPill(icon = icon, text = stringResource(text), modifier = Modifier.testTag("multiplayer_paused"))
}

@Composable
private fun MissingPlayerRow(
    name: String,
    seat: Int,
    symbol: PlayerSymbol,
    onRemove: (() -> Unit)?,
    removeTag: String,
) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        PlayerAvatar(name = name, seat = seat, symbol = symbol, status = SeatStatus.OFFLINE, size = 40.dp)
        Text(name, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
        onRemove?.let { RemoveButton(name, Modifier.testTag(removeTag), it) }
    }
}

@Composable
internal fun RemoveButton(name: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    FilledTonalButton(
        onClick = onClick,
        modifier = modifier.heightIn(min = 40.dp),
        contentPadding = PaddingValues(horizontal = 12.dp),
        colors =
            ButtonDefaults.filledTonalButtonColors(
                containerColor = MaterialTheme.colorScheme.errorContainer,
                contentColor = MaterialTheme.colorScheme.onErrorContainer,
            ),
    ) {
        Icon(
            Icons.Rounded.PersonRemove,
            contentDescription = stringResource(R.string.mp_remove_player, name),
            modifier = Modifier.size(18.dp),
        )
        Text(stringResource(R.string.mp_remove), Modifier.padding(start = 6.dp))
    }
}

/** The device lost its required connection for the whole grace period. */
@Composable
internal fun MultiplayerConnectionDefeat(
    missingNames: List<String>,
    lobby: MultiplayerLobbyState,
    onLobby: () -> Unit,
) {
    val reason =
        when {
            lobby.isHost -> R.string.mp_connection_defeat_body
            lobby.role == LobbyRole.GUEST -> R.string.mp_connection_defeat_guest
            else -> R.string.mp_connection_abandoned
        }
    Box(Modifier.fillMaxSize().testTag("multiplayer_defeat")) {
        MultiplayerMessagePane(
            icon = Icons.Rounded.SentimentDissatisfied,
            title = stringResource(R.string.mp_connection_defeat_title),
            body = stringResource(reason),
        ) {
            if (missingNames.isNotEmpty()) {
                StatusPill(
                    Icons.Rounded.LinkOff,
                    stringResource(R.string.mp_missing_players, missingNames.joinToString()),
                )
            }
            Button(
                onClick = onLobby,
                modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp).testTag("multiplayer_defeat_lobby"),
            ) {
                Icon(Icons.Rounded.Replay, contentDescription = null)
                Text(stringResource(R.string.mp_return_lobby), Modifier.padding(start = 8.dp))
            }
        }
    }
}

@Composable
internal fun MultiplayerPermissionPane(onRequest: () -> Unit, onSettings: () -> Unit, onLeave: () -> Unit) {
    MultiplayerMessagePane(
        icon = Icons.Rounded.NearMe,
        title = stringResource(R.string.mp_play_together),
        body = stringResource(R.string.mp_permissions),
        isProblem = false,
    ) {
        Button(onClick = onRequest, modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)) {
            Text(stringResource(R.string.mp_allow_permissions))
        }
        OutlinedButton(
            onClick = onSettings,
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
            border = inkBorder(),
        ) {
            Icon(Icons.Rounded.Settings, contentDescription = null, modifier = Modifier.size(18.dp))
            Text(stringResource(R.string.mp_open_settings), Modifier.padding(start = 8.dp))
        }
        MultiplayerConnectionHelp()
        LeaveTextButton(onLeave)
    }
}

@Composable
internal fun MultiplayerRadioPane(issue: NearbyRadioIssue, onSettings: (String) -> Unit, onLeave: () -> Unit) {
    val message =
        when (issue) {
            NearbyRadioIssue.BLUETOOTH_OFF -> R.string.mp_bluetooth_off
            NearbyRadioIssue.WIFI_OFF -> R.string.mp_wifi_off
            NearbyRadioIssue.BOTH_OFF -> R.string.mp_radios_off
            NearbyRadioIssue.UNAVAILABLE -> R.string.mp_radios_unavailable
        }
    MultiplayerMessagePane(
        icon = Icons.Rounded.LinkOff,
        title = stringResource(R.string.mp_play_together),
        body = stringResource(message),
    ) {
        val button = Modifier.fillMaxWidth().heightIn(min = 56.dp)
        if (issue == NearbyRadioIssue.BLUETOOTH_OFF || issue == NearbyRadioIssue.BOTH_OFF) {
            Button(onClick = { onSettings(Settings.ACTION_BLUETOOTH_SETTINGS) }, modifier = button) {
                Text(stringResource(R.string.mp_bluetooth_settings))
            }
        }
        if (issue == NearbyRadioIssue.WIFI_OFF || issue == NearbyRadioIssue.BOTH_OFF) {
            Button(onClick = { onSettings(Settings.ACTION_WIFI_SETTINGS) }, modifier = button) {
                Text(stringResource(R.string.mp_wifi_settings))
            }
        }
        MultiplayerConnectionHelp()
        LeaveTextButton(onLeave)
    }
}

@Composable
internal fun MultiplayerUnavailablePane(onRetry: () -> Unit, onLeave: () -> Unit) {
    MultiplayerMessagePane(
        icon = Icons.Rounded.WifiOff,
        title = stringResource(R.string.mp_play_together),
        body = stringResource(R.string.mp_connection_unavailable),
    ) {
        Button(onClick = onRetry, modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)) {
            Icon(Icons.Rounded.Replay, contentDescription = null)
            Text(stringResource(R.string.mp_retry), Modifier.padding(start = 8.dp))
        }
        MultiplayerConnectionHelp()
        LeaveTextButton(onLeave)
    }
}

@Composable
internal fun MultiplayerMessagePane(
    icon: ImageVector,
    title: String,
    body: String,
    isProblem: Boolean = true,
    actions: @Composable ColumnScope.() -> Unit,
) {
    // A centred sticker with a big icon, a title, one short sentence and its actions.
    val scheme = MaterialTheme.colorScheme
    FillingScrollColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(24.dp)) {
        StickerCard(Modifier.widthIn(max = 440.dp).fillMaxWidth()) {
            Column(
                Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                HeroIcon(
                    icon = icon,
                    container = if (isProblem) scheme.errorContainer else scheme.primaryContainer,
                    content = if (isProblem) scheme.onErrorContainer else scheme.onPrimaryContainer,
                )
                Text(title, style = MaterialTheme.typography.headlineMedium, textAlign = TextAlign.Center)
                Text(body, style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Center)
                actions()
            }
        }
    }
}

internal const val RECONNECT_GRACE_MS = NearbyLimits.RECONNECT_TIMEOUT_MS
