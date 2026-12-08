/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberSliderState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import de.koehlerspeyer.games.kritzelguess.R
import de.koehlerspeyer.games.kritzelguess.game.GameFormat
import de.koehlerspeyer.games.kritzelguess.game.GameMode
import de.koehlerspeyer.games.kritzelguess.game.MAX_ROUND_DURATION_MS
import de.koehlerspeyer.games.kritzelguess.game.MIN_ROUND_DURATION_MS
import de.koehlerspeyer.games.kritzelguess.game.multiplayer.MultiplayerSettings
import de.koehlerspeyer.games.kritzelguess.multiplayer.LobbyPlayer
import de.koehlerspeyer.games.kritzelguess.multiplayer.LobbyRole
import de.koehlerspeyer.games.kritzelguess.multiplayer.MultiplayerLobbyState
import kotlin.math.roundToInt

@Composable
internal fun MultiplayerLobbyScreen(
    lobby: MultiplayerLobbyState,
    settings: MultiplayerSettings,
    ready: Set<String>,
    actions: MultiplayerLobbyActions,
) {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp).testTag("multiplayer_lobby"),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(stringResource(R.string.mp_play_together), style = MaterialTheme.typography.headlineSmall)
            TextButton(onClick = actions.leave, modifier = Modifier.testTag("multiplayer_leave")) {
                Text(stringResource(R.string.mp_leave))
            }
        }
        Text(stringResource(R.string.mp_local_hint), style = MaterialTheme.typography.bodyMedium)
        lobby.notice?.let { Text(stringResource(it), color = MaterialTheme.colorScheme.error) }
        OutlinedTextField(
            value = lobby.nickname,
            onValueChange = actions.nickname,
            label = { Text(stringResource(R.string.mp_nickname)) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("multiplayer_nickname"),
        )
        MultiplayerNearbyList(lobby, ready, actions)
        if (lobby.isHost || lobby.isJoinAllowed) {
            MultiplayerSettingsEditor(settings, actions.settings)
        } else if (lobby.role == LobbyRole.GUEST) {
            MultiplayerGuestSettings(settings)
        }
        if (lobby.role in setOf(LobbyRole.HOST, LobbyRole.GUEST)) {
            MultiplayerLobbyReadiness(lobby, ready, actions)
        }
    }
}

@Composable
private fun MultiplayerPlayerList(lobby: MultiplayerLobbyState, ready: Set<String>, actions: MultiplayerLobbyActions) {
    Text(stringResource(R.string.mp_players), style = MaterialTheme.typography.titleMedium)
    lobby.players.forEach { player ->
        MultiplayerPlayerRow(player = player, lobby = lobby, ready = ready, actions = actions)
    }
}

@Composable
private fun MultiplayerLobbyReadiness(
    lobby: MultiplayerLobbyState,
    ready: Set<String>,
    actions: MultiplayerLobbyActions,
) {
    if (lobby.isHost) {
        val areOthersReady = lobby.players.filter { it.id != lobby.selfId }.all { it.isConnected && it.id in ready }
        val hint =
            when {
                lobby.players.size < 2 -> R.string.mp_wait_players
                !areOthersReady -> R.string.mp_wait_ready
                else -> R.string.mp_everyone_ready
            }
        Text(stringResource(hint))
        Button(
            onClick = actions.start,
            enabled = lobby.players.size >= 2 && areOthersReady,
            modifier = Modifier.fillMaxWidth().testTag("multiplayer_start"),
        ) {
            Text(stringResource(R.string.mp_start))
        }
    } else {
        Button(onClick = actions.ready, modifier = Modifier.fillMaxWidth().testTag("multiplayer_ready")) {
            Text(stringResource(if (lobby.selfId in ready) R.string.mp_mark_not_ready else R.string.mp_mark_ready))
        }
    }
}

@Composable
private fun MultiplayerSettingsEditor(settings: MultiplayerSettings, onSettings: (MultiplayerSettings) -> Unit) {
    Text(stringResource(R.string.mp_settings), style = MaterialTheme.typography.titleMedium)
    MultiplayerFormatPicker(settings, onSettings)
    if (settings.format == GameFormat.ALL_YOU_CAN_DRAW) {
        Text(stringResource(R.string.mp_survival_rules), style = MaterialTheme.typography.bodyMedium)
    }
    MultiplayerDifficultyPicker(settings, onSettings)
    if (settings.format == GameFormat.POINTS_CHALLENGE) {
        Text(stringResource(R.string.mp_round_count, settings.rounds))
        val sliderState =
            rememberSliderState(
                value = settings.rounds.toFloat(),
                steps = MAX_MULTIPLAYER_UI_ROUNDS - 2,
                trackRange = 1f..MAX_MULTIPLAYER_UI_ROUNDS.toFloat(),
            )
        SideEffect { sliderState.value = settings.rounds.toFloat() }
        Slider(
            state = sliderState,
            onValueChange = { onSettings(settings.copy(rounds = it.roundToInt())) },
            modifier = Modifier.testTag("multiplayer_round_count"),
        )
    }
    MultiplayerTimerPicker(settings, onSettings)
}

@Composable
private fun MultiplayerGuestSettings(settings: MultiplayerSettings) {
    val format =
        if (settings.format == GameFormat.POINTS_CHALLENGE) R.string.points_challenge else R.string.all_you_can_draw
    Text(stringResource(format), style = MaterialTheme.typography.titleMedium)
    if (settings.format == GameFormat.ALL_YOU_CAN_DRAW) {
        Text(stringResource(R.string.mp_survival_rules))
    } else {
        Text(stringResource(R.string.mp_round_count, settings.rounds))
    }
    val difficulty =
        when (settings.mode) {
            GameMode.EASY -> R.string.mode_easy
            GameMode.MEDIUM -> R.string.mode_medium
            GameMode.DIFFICULT -> R.string.mode_difficult
            GameMode.INCREASING -> R.string.mode_increasing
            GameMode.RANDOM -> R.string.mode_random
        }
    val duration = settings.durationMs.takeIf { it > 0 } ?: settings.mode.fixedModel?.defaultRoundDurationMs
    val time =
        if (duration != null) {
            stringResource(R.string.seconds_short, (duration / MILLIS_PER_SECOND).toInt())
        } else {
            stringResource(R.string.mp_default_time)
        }
    Text(stringResource(R.string.mp_guest_settings, stringResource(difficulty), time))
}

@Composable
private fun MultiplayerFormatPicker(settings: MultiplayerSettings, onSettings: (MultiplayerSettings) -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        GameFormat.entries.forEach { format ->
            FilterChip(
                selected = settings.format == format,
                onClick = {
                    onSettings(
                        settings.copy(
                            format = format,
                            mode =
                                if (format == GameFormat.ALL_YOU_CAN_DRAW) {
                                    GameMode.EASY
                                } else {
                                    settings.mode
                                },
                        ),
                    )
                },
                label = {
                    Text(
                        stringResource(
                            if (format == GameFormat.POINTS_CHALLENGE) {
                                R.string.points_challenge
                            } else {
                                R.string.all_you_can_draw
                            },
                        ),
                    )
                },
            )
        }
    }
}

@Composable
private fun MultiplayerDifficultyPicker(settings: MultiplayerSettings, onSettings: (MultiplayerSettings) -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        GameMode.entries
            .filter { settings.format != GameFormat.ALL_YOU_CAN_DRAW || it.fixedModel != null }
            .forEach { mode ->
                FilterChip(
                    selected = settings.mode == mode,
                    onClick = { onSettings(settings.copy(mode = mode)) },
                    label = {
                        Text(
                            stringResource(
                                when (mode) {
                                    GameMode.EASY -> R.string.mode_easy
                                    GameMode.MEDIUM -> R.string.mode_medium
                                    GameMode.DIFFICULT -> R.string.mode_difficult
                                    GameMode.INCREASING -> R.string.mode_increasing
                                    GameMode.RANDOM -> R.string.mode_random
                                },
                            ),
                        )
                    },
                )
            }
    }
}

@Composable
private fun MultiplayerTimerPicker(settings: MultiplayerSettings, onSettings: (MultiplayerSettings) -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        (listOf(0L) + (MIN_ROUND_DURATION_MS..MAX_ROUND_DURATION_MS step MULTIPLAYER_DURATION_STEP_MS).toList())
            .forEach { duration ->
                FilterChip(
                    selected = settings.durationMs == duration,
                    onClick = { onSettings(settings.copy(durationMs = duration)) },
                    label = {
                        Text(
                            if (duration == 0L) {
                                stringResource(R.string.mp_default_time)
                            } else {
                                stringResource(R.string.seconds_short, (duration / MILLIS_PER_SECOND).toInt())
                            },
                        )
                    },
                )
            }
    }
}

private const val MULTIPLAYER_DURATION_STEP_MS = 15_000L
private const val MAX_MULTIPLAYER_UI_ROUNDS = 12

@Composable
private fun MultiplayerPlayerRow(
    player: LobbyPlayer,
    lobby: MultiplayerLobbyState,
    ready: Set<String>,
    actions: MultiplayerLobbyActions,
) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Column(Modifier.weight(1f)) {
            Text(player.name, style = MaterialTheme.typography.titleSmall)
            Text(
                stringResource(
                    when {
                        !player.isConnected -> R.string.mp_disconnected
                        player.id == lobby.hostId -> R.string.mp_host
                        player.id in ready -> R.string.mp_ready
                        else -> R.string.mp_not_ready
                    },
                ),
            )
        }
        if (lobby.isHost && player.id != lobby.selfId) {
            TextButton(onClick = { actions.kick(player.id) }, modifier = Modifier.testTag("kick_${player.id}")) {
                Text(stringResource(R.string.mp_remove))
            }
        }
    }
}

@Composable
private fun MultiplayerNearbyList(lobby: MultiplayerLobbyState, ready: Set<String>, actions: MultiplayerLobbyActions) {
    if (lobby.isJoinAllowed) {
        Text(stringResource(R.string.mp_your_lobby), style = MaterialTheme.typography.titleMedium)
        OutlinedTextField(
            value = lobby.lobbyName,
            onValueChange = actions.rename,
            label = { Text(stringResource(R.string.mp_lobby_name)) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("multiplayer_lobby_name"),
        )
        Text(stringResource(R.string.mp_nearby_lobbies), style = MaterialTheme.typography.titleMedium)
        if (lobby.lobbies.isEmpty()) {
            Text(stringResource(R.string.mp_searching))
        }
        lobby.lobbies.forEach { found ->
            OutlinedButton(
                onClick = { actions.join(found.id) },
                modifier = Modifier.fillMaxWidth().testTag("join_${found.id}"),
            ) {
                Text(found.name, Modifier.weight(1f))
                Text(stringResource(R.string.mp_join))
            }
        }
    } else if (lobby.role == LobbyRole.JOINING) {
        Text(stringResource(R.string.mp_joining))
    } else {
        Text(lobby.lobbyName, style = MaterialTheme.typography.titleLarge)
        MultiplayerPlayerList(lobby, ready, actions)
    }
}
