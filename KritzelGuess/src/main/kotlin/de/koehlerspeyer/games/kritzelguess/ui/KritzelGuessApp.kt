/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.compose.rememberNavController
import de.koehlerspeyer.games.kritzelguess.BuildConfig
import de.koehlerspeyer.games.kritzelguess.R
import de.koehlerspeyer.games.kritzelguess.data.PlayerRepository
import de.koehlerspeyer.games.kritzelguess.game.AppRoute
import de.koehlerspeyer.games.kritzelguess.game.GameState
import de.koehlerspeyer.games.kritzelguess.game.GameViewModel

@Composable
internal fun KritzelGuessApp(gameViewModel: GameViewModel) {
    val state by gameViewModel.state.collectAsStateWithLifecycle()
    val preferences = rememberHomePreferences(gameViewModel)
    var isShowPlayerSetup by rememberSaveable { mutableStateOf(false) }
    val scores = rememberGameScores(state)
    var isShowHighScores by rememberSaveable { mutableStateOf(false) }
    var isShowMultiplayer by rememberSaveable { mutableStateOf(false) }
    val parentPermissions by rememberParentPermissions(rememberParentRepository())
    LaunchedEffect(parentPermissions.isNearbyEnabled) {
        if (!parentPermissions.isNearbyEnabled) isShowMultiplayer = false
    }
    val togetherGate = rememberFeatureGate(GatedFeature.PLAY_TOGETHER) { isShowMultiplayer = true }
    val nav = rememberNavController()
    val audio =
        rememberGameMusicEffect(
            gameViewModel = gameViewModel,
            state = state,
            isMusicEnabled = preferences.isMusicEnabled,
            isMultiplayerVisible = isShowMultiplayer,
        )
    GameLifecycleEffect(gameViewModel)
    if (!isShowMultiplayer) GameNavigationEffect(state.route, nav)
    var isConfirm by rememberSaveable { mutableStateOf(false) }
    PauseMenuEffect(gameViewModel, isConfirm)
    KeepScreenOnEffect(!isShowMultiplayer && state.route == AppRoute.Game && !state.isResumeHeld)
    // Measured here rather than with BoxWithConstraints: subcomposing the NavHost would let the
    // route effect above run before the navigation graph exists.
    var rootSize by remember { mutableStateOf(IntSize.Zero) }
    val isWideDialogs = useWideDialogs(rootSize)
    CompositionLocalProvider(LocalWrongGuessSound provides audio.onWrongGuess) {
        Surface(Modifier.fillMaxSize().onSizeChanged { rootSize = it }, color = MaterialTheme.colorScheme.background) {
            if (isShowMultiplayer && parentPermissions.isNearbyEnabled) {
                MultiplayerContent(gameViewModel, audio.onConnectionDefeat) { isShowMultiplayer = false }
            } else {
                GameNavigationHost(
                    nav = nav,
                    gameViewModel = gameViewModel,
                    highScores = scores.current,
                    preferences = preferences,
                    actions =
                        AppActions(
                            onPlay = { isShowPlayerSetup = true },
                            onHighScores = { isShowHighScores = true },
                            onExit = { isConfirm = true },
                            onTogether = togetherGate.request,
                        ),
                )
            }
        }
    }
    // Register after NavHost so Back always follows the session's explicit policy.
    BackHandler(!isShowMultiplayer && state.route != AppRoute.Home) {
        if (state.route == AppRoute.Game) isConfirm = true else gameViewModel.home()
    }
    PauseDialogs(state = state, viewModel = gameViewModel, isMenuOpen = isConfirm) { isConfirm = it }
    if (state.error != null && !isShowMultiplayer) ModelErrorDialog(state, gameViewModel)
    PlayerSetupOverlay(show = isShowPlayerSetup, state = state, gameViewModel = gameViewModel) {
        isShowPlayerSetup = false
    }
    HighScoresOverlay(scores = scores, state = state, isShown = isShowHighScores, isWide = isWideDialogs) {
        isShowHighScores = false
    }
}

@Composable
private fun MultiplayerContent(
    gameViewModel: GameViewModel,
    onConnectionDefeat: (String) -> Unit,
    onExit: () -> Unit,
) {
    Surface(Modifier.fillMaxSize().safeDrawingPadding()) {
        MultiplayerRoute(gameViewModel, onConnectionDefeat, onExit)
    }
}

@Composable
private fun HighScoresOverlay(
    scores: GameScores,
    state: GameState,
    isShown: Boolean,
    isWide: Boolean,
    onDismiss: () -> Unit,
) {
    if (isShown) {
        HighScoresDialog(
            entries = scores.current,
            legacyEntries = scores.legacy,
            twoColumns = isWide,
            explanation = leaderboardExplanation(state),
        ) {
            onDismiss()
        }
    }
}

@Composable
private fun PlayerSetupOverlay(show: Boolean, state: GameState, gameViewModel: GameViewModel, onDismiss: () -> Unit) {
    if (show) {
        SavedPlayerSetup(solo = state.isAllYouCanDraw, onDismiss = onDismiss) { names ->
            onDismiss()
            gameViewModel.playAgain(names)
        }
    }
}

@Composable
private fun ModelErrorDialog(state: GameState, gameViewModel: GameViewModel) {
    AlertDialog(
        onDismissRequest = {},
        title = { Text(stringResource(R.string.error_title)) },
        // state.error keeps the technical cause for tests and diagnostics; players get a translated explanation.
        text = { Text(stringResource(R.string.error_body)) },
        confirmButton = {
            Column {
                TextButton(onClick = gameViewModel::retry) { Text(stringResource(R.string.retry)) }
                // Demo mode never recognizes drawings, so store builds do not offer it.
                if (state.isDemoAllowed && BuildConfig.DEBUG) {
                    TextButton(onClick = gameViewModel::continueInDemo) {
                        Text(stringResource(R.string.continue_demo))
                    }
                }
            }
        },
        dismissButton = { TextButton(onClick = gameViewModel::home) { Text(stringResource(R.string.home)) } },
    )
}

/** Only demo mode needs a note: without a model the guesses are simulated. */
@Composable
internal fun DemoNotice(isDemo: Boolean, centered: Boolean = false) {
    if (isDemo) {
        Text(
            text = stringResource(R.string.demo_notice),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.primary,
            textAlign = if (centered) TextAlign.Center else TextAlign.Start,
        )
    }
}

@Composable
private fun useWideDialogs(rootSize: IntSize): Boolean {
    return with(LocalDensity.current) {
        val width = rootSize.width.toDp()
        val height = rootSize.height.toDp()
        width >= 900.dp && height >= 560.dp && width > height
    }
}

@Composable
private fun SavedPlayerSetup(
    solo: Boolean,
    onDismiss: () -> Unit,
    onStart: (List<String>) -> Unit,
) {
    val context = LocalContext.current
    val repository = remember(context) { PlayerRepository(context) }
    val saved = remember(repository) { repository.load() }
    PlayerSetupDialog(
        initial = saved,
        solo = solo,
        onConfirm = { setup ->
            repository.save(if (solo) saved.copy(names = listOf(setup.names.first()) + saved.names.drop(1)) else setup)
            onStart(setup.activeNames)
        },
        onDismiss = onDismiss,
    )
}
