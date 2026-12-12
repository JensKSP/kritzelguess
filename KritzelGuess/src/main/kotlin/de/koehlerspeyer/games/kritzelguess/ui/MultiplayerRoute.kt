/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.core.net.toUri
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import de.koehlerspeyer.games.kritzelguess.data.MatchRoundsRepository
import de.koehlerspeyer.games.kritzelguess.data.PlayerStatsRepository
import de.koehlerspeyer.games.kritzelguess.game.GameViewModel
import de.koehlerspeyer.games.kritzelguess.game.PlayerStatsRecorder
import de.koehlerspeyer.games.kritzelguess.game.multiplayer.MultiplayerUiState
import de.koehlerspeyer.games.kritzelguess.game.multiplayer.MultiplayerViewModel
import de.koehlerspeyer.games.kritzelguess.game.multiplayer.isFinalOutcomeCommitted
import de.koehlerspeyer.games.kritzelguess.game.multiplayer.recordPlayerStats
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
    ConnectionDefeatEffect(defeatKey, onConnectionDefeat)
    val leaveConfirmation = rememberSaveable { mutableStateOf(false) }
    val leave =
        rememberMultiplayerLeaveAction(
            // A lost match is over, so leaving the defeat screen needs no warning.
            isConfirmationRequired =
                !isMultiplayerDefeated(lobby, state) && needsMultiplayerLeaveConfirm(lobby, state.match),
            isHost = lobby.isHost,
            confirmation = leaveConfirmation,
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
    val hiddenReplays = rememberHiddenReplays(lobby.selfId)
    CompositionLocalProvider(LocalHiddenReplays provides hiddenReplays) {
        MultiplayerRouteContent(
            controller = controller,
            arePermissionsGranted = arePermissionsGranted,
            onRequest = { request.launch(NearbyPermissions.required()) },
            onLeave = leave,
            isLeaveConfirming = leaveConfirmation.value,
        )
    }
    lobby.verification?.let { JoinRequestDialog(it, controller.session::confirmConnection) }
    lobby.notice?.let { NoticeDialog(it, controller.session::dismissNotice) }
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
internal fun rememberMultiplayerController(gameViewModel: GameViewModel): MultiplayerViewModel {
    val context = LocalContext.current
    val factory =
        remember(context.applicationContext, gameViewModel) {
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T =
                    MultiplayerViewModel(context.applicationContext, gameViewModel).apply {
                        val appContext = context.applicationContext
                        recordPlayerStats(
                            recorder = PlayerStatsRecorder(PlayerStatsRepository(appContext)),
                            progress = MatchRoundsRepository(appContext),
                        )
                    } as T
            }
        }
    return viewModel(key = "nearby-multiplayer", factory = factory)
}

@Composable
private fun MultiplayerRouteContent(
    controller: MultiplayerViewModel,
    arePermissionsGranted: Boolean,
    onRequest: () -> Unit,
    onLeave: () -> Unit,
    isLeaveConfirming: Boolean,
) {
    val context = LocalContext.current
    val lobby by controller.lobby.collectAsStateWithLifecycle()
    val state by controller.state.collectAsStateWithLifecycle()
    val radioIssue = lobby.radioIssue
    if (isMultiplayerDefeated(lobby, state)) {
        MultiplayerConnectionDefeat(
            missingNames = state.missingPlayerNames,
            lobby = lobby,
            onLobby = controller::backToLobbyAfterDefeat,
        )
    } else if (!arePermissionsGranted) {
        MultiplayerPermissionPane(
            onRequest = onRequest,
            onSettings = {
                context.startActivity(
                    Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, "package:${context.packageName}".toUri()),
                )
            },
            onLeave = onLeave,
        )
    } else if (!lobby.isAvailable && state.match == null) {
        MultiplayerUnavailablePane(
            onRetry = {
                controller.leave()
                controller.open()
            },
            onLeave = onLeave,
        )
    } else if (radioIssue != null && state.match == null) {
        MultiplayerRadioPane(issue = radioIssue, onSettings = context::openRadioSettings, onLeave = onLeave)
    } else if (state.match == null) {
        MultiplayerLobbyScreen(
            lobby = lobby,
            settings = state.settings,
            ready = state.ready,
            actions =
                MultiplayerLobbyActions(
                    nickname = controller.session::setNickname,
                    symbol = controller.session::setSymbol,
                    join = controller.session::join,
                    cancelJoin = { controller.session.confirmConnection(false) },
                    kick = controller.session::kick,
                    ready = controller::ready,
                    start = controller::start,
                    settings = controller::settings,
                    leave = onLeave,
                ),
            notice = state.notice,
        )
    } else {
        MultiplayerMatchScreen(
            controller = controller,
            ui = state,
            lobby = lobby,
            onLeave = onLeave,
            isLeaveConfirming = isLeaveConfirming,
        )
    }
}

private fun Context.openRadioSettings(action: String) {
    // Some devices only expose the main Settings screen. Managed profiles can restrict both.
    if (!tryOpenSettings(action)) tryOpenSettings(Settings.ACTION_SETTINGS)
}

private fun Context.tryOpenSettings(action: String): Boolean =
    try {
        startActivity(Intent(action))
        true
    } catch (_: ActivityNotFoundException) {
        false
    } catch (_: SecurityException) {
        false
    }

private fun isMultiplayerDefeated(lobby: MultiplayerLobbyState, state: MultiplayerUiState): Boolean =
    state.match?.isFinalOutcomeCommitted != true && (lobby.isDefeated || state.isConnectionDefeat)

/** Announces each defeat once. The saved key keeps an Activity recreation from announcing it again. */
@Composable
internal fun ConnectionDefeatEffect(defeatKey: String?, onConnectionDefeat: (String) -> Unit) {
    var announced by rememberSaveable { mutableStateOf<String?>(null) }
    LaunchedEffect(defeatKey) {
        if (defeatKey != null && defeatKey != announced) {
            announced = defeatKey
            onConnectionDefeat(defeatKey)
        }
    }
}
