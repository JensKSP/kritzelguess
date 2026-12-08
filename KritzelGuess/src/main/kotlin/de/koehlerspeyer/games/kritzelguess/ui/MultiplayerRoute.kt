/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui

import android.content.Intent
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import de.koehlerspeyer.games.kritzelguess.R
import de.koehlerspeyer.games.kritzelguess.game.GameViewModel
import de.koehlerspeyer.games.kritzelguess.game.multiplayer.MultiplayerViewModel
import de.koehlerspeyer.games.kritzelguess.game.multiplayer.isFinalOutcomeCommitted
import de.koehlerspeyer.games.kritzelguess.multiplayer.ConnectionVerification
import de.koehlerspeyer.games.kritzelguess.multiplayer.LobbyRole
import de.koehlerspeyer.games.kritzelguess.multiplayer.MultiplayerLobbyState
import de.koehlerspeyer.games.kritzelguess.multiplayer.NearbyPermissions

@Composable
internal fun MultiplayerRoute(
    gameViewModel: GameViewModel,
    onConnectionDefeat: (String) -> Unit,
    onExit: () -> Unit,
) {
    val context = LocalContext.current
    val controller = rememberMultiplayerController(gameViewModel)
    val lobby by controller.lobby.collectAsStateWithLifecycle()
    var arePermissionsGranted by remember { mutableStateOf(NearbyPermissions.granted(context)) }
    val state by controller.state.collectAsStateWithLifecycle()
    val defeatKey =
        multiplayerDefeatCueKey(
            match = state.match,
            isConnectionDefeat = state.isConnectionDefeat,
            sessionId = lobby.selfId,
        )
    LaunchedEffect(defeatKey) { defeatKey?.let(onConnectionDefeat) }
    val leave =
        rememberMultiplayerLeaveAction(
            isConfirmationRequired = needsMultiplayerLeaveConfirm(lobby, state.match),
            isHost = lobby.isHost,
        ) {
            controller.leave()
            onExit()
        }
    val request =
        rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
            arePermissionsGranted = NearbyPermissions.granted(context)
            if (arePermissionsGranted) controller.open()
        }
    LaunchedEffect(controller) {
        if (arePermissionsGranted) controller.open() else request.launch(NearbyPermissions.required())
    }
    MultiplayerLifecycle(controller) {
        val isGranted = NearbyPermissions.granted(context)
        if (isGranted && !arePermissionsGranted) controller.open()
        arePermissionsGranted = isGranted
    }
    MultiplayerRouteContent(
        controller = controller,
        arePermissionsGranted = arePermissionsGranted,
        onRequest = { request.launch(NearbyPermissions.required()) },
        onLeave = leave,
    )
    lobby.verification?.let { pending ->
        MultiplayerVerificationDialog(
            verification = pending,
            onConnection = controller.session::confirmConnection,
        )
    }
}

@Composable
private fun MultiplayerUnavailablePane(controller: MultiplayerViewModel, onLeave: () -> Unit) {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text(stringResource(R.string.mp_connection_unavailable))
        Button(
            onClick = {
                controller.leave()
                controller.open()
            },
        ) {
            Text(stringResource(R.string.mp_retry))
        }
        TextButton(onClick = onLeave) { Text(stringResource(R.string.mp_leave)) }
    }
}

@Composable
private fun MultiplayerLifecycle(controller: MultiplayerViewModel, onForeground: () -> Unit) {
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val view = LocalView.current
    DisposableEffect(lifecycle, view, controller) {
        val isScreenPreviouslyKeptOn = view.keepScreenOn
        view.keepScreenOn = true
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> {
                    controller.session.setForeground(true)
                    onForeground()
                }
                Lifecycle.Event.ON_STOP -> {
                    controller.session.setForeground(false)
                }
                Lifecycle.Event.ON_CREATE,
                Lifecycle.Event.ON_RESUME,
                Lifecycle.Event.ON_PAUSE,
                Lifecycle.Event.ON_DESTROY,
                Lifecycle.Event.ON_ANY -> {}
            }
        }
        lifecycle.addObserver(observer)
        controller.session.setForeground(lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED))
        onDispose {
            view.keepScreenOn = isScreenPreviouslyKeptOn
            lifecycle.removeObserver(observer)
        }
    }
}

@Composable
private fun MultiplayerVerificationDialog(
    verification: ConnectionVerification,
    onConnection: (Boolean) -> Unit,
) {
    AlertDialog(
        onDismissRequest = { onConnection(false) },
        title = { Text(stringResource(R.string.mp_verification_title)) },
        text = {
            Column {
                Text(verification.name)
                Text(stringResource(R.string.mp_verification_code, verification.code))
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onConnection(true) },
                modifier = Modifier.testTag("multiplayer_confirm"),
            ) {
                Text(stringResource(R.string.mp_confirm))
            }
        },
        dismissButton = {
            TextButton(onClick = { onConnection(false) }) {
                Text(stringResource(R.string.mp_cancel))
            }
        },
    )
}

@Composable
internal fun rememberMultiplayerController(gameViewModel: GameViewModel): MultiplayerViewModel {
    val context = LocalContext.current
    val factory =
        remember(context.applicationContext, gameViewModel) {
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T =
                    MultiplayerViewModel(context.applicationContext, gameViewModel) as T
            }
        }
    return viewModel(key = "nearby-multiplayer", factory = factory)
}

@Composable
private fun MultiplayerPermissionPane(onRequest: () -> Unit, onLeave: () -> Unit) {
    val context = LocalContext.current
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text(stringResource(R.string.mp_play_together), style = MaterialTheme.typography.headlineSmall)
        Text(stringResource(R.string.mp_permissions))
        Button(onClick = onRequest) {
            Text(stringResource(R.string.mp_allow_permissions))
        }
        TextButton(
            onClick = {
                context.startActivity(
                    Intent(
                        Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                        "package:${context.packageName}".toUri(),
                    ),
                )
            },
        ) {
            Text(stringResource(R.string.mp_open_settings))
        }
        TextButton(onClick = onLeave) { Text(stringResource(R.string.mp_leave)) }
    }
}

@Composable
private fun MultiplayerRouteContent(
    controller: MultiplayerViewModel,
    arePermissionsGranted: Boolean,
    onRequest: () -> Unit,
    onLeave: () -> Unit,
) {
    val lobby by controller.lobby.collectAsStateWithLifecycle()
    val state by controller.state.collectAsStateWithLifecycle()
    val isDefeated = state.match?.isFinalOutcomeCommitted != true && (lobby.isDefeated || state.isConnectionDefeat)
    if (isDefeated) {
        MultiplayerConnectionDefeat(
            missingNames = state.missingPlayerNames,
            lobby = lobby,
            onLobby = controller::backToLobbyAfterDefeat,
        )
    } else if (!arePermissionsGranted) {
        MultiplayerPermissionPane(onRequest = onRequest, onLeave = onLeave)
    } else if (!lobby.isAvailable && state.match == null) {
        MultiplayerUnavailablePane(controller, onLeave)
    } else if (state.match == null) {
        MultiplayerLobbyScreen(
            lobby = lobby,
            settings = state.settings,
            ready = state.ready,
            actions =
                MultiplayerLobbyActions(
                    rename = controller.session::renameLobby,
                    nickname = controller.session::setNickname,
                    join = controller.session::join,
                    kick = controller.session::kick,
                    ready = controller::ready,
                    start = controller::start,
                    settings = controller::settings,
                    leave = onLeave,
                ),
        )
    } else {
        MultiplayerMatchScreen(controller = controller, ui = state, lobby = lobby, onLeave = onLeave)
    }
}

@Composable
private fun MultiplayerConnectionDefeat(
    missingNames: List<String>,
    lobby: MultiplayerLobbyState,
    onLobby: () -> Unit,
) {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp).testTag("multiplayer_defeat"),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text(stringResource(R.string.mp_connection_defeat_title), style = MaterialTheme.typography.headlineLarge)
        val reason =
            when {
                lobby.isHost -> R.string.mp_connection_defeat_body
                lobby.role == LobbyRole.GUEST -> R.string.mp_connection_defeat_guest
                else -> R.string.mp_connection_abandoned
            }
        Text(stringResource(reason))
        if (missingNames.isNotEmpty()) {
            Text(stringResource(R.string.mp_missing_players, missingNames.joinToString()))
        }
        Button(onClick = onLobby, modifier = Modifier.testTag("multiplayer_defeat_lobby")) {
            Text(stringResource(R.string.mp_return_lobby))
        }
    }
}
