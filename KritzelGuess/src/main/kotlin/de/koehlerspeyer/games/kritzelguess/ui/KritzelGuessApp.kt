/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.compose.rememberNavController
import de.koehlerspeyer.games.kritzelguess.BuildConfig
import de.koehlerspeyer.games.kritzelguess.R
import de.koehlerspeyer.games.kritzelguess.game.AppRoute
import de.koehlerspeyer.games.kritzelguess.game.GameFormat
import de.koehlerspeyer.games.kritzelguess.game.GameState
import de.koehlerspeyer.games.kritzelguess.game.GameViewModel

/** The app. Its dialogs hold back its own badge ceremonies, not those of another activity's composition. */
@Composable
internal fun KritzelGuessApp(gameViewModel: GameViewModel) {
    val openDialogs = remember { OpenDialogs() }
    CompositionLocalProvider(LocalOpenDialogs provides openDialogs) { AppContent(gameViewModel) }
}

// The root wires the screens, dialogs and effects together; each of them lives in its own function.
@Suppress("LongMethod")
@Composable
private fun AppContent(gameViewModel: GameViewModel) {
    val state by gameViewModel.state.collectAsStateWithLifecycle()
    val profile = rememberProfileState()
    val preferences = rememberHomePreferences(gameViewModel).copy(profile = profile.profile)
    val localPlay = rememberLocalPlay()
    val scores = rememberGameScores(state)
    var isShowHighScores by rememberSaveable { mutableStateOf(false) }
    var homePage by rememberSaveable { mutableStateOf(HomePage.START) }
    // After a game, Home starts over with its first page.
    LaunchedEffect(state.route) { if (state.route == AppRoute.Game) homePage = HomePage.START }
    val multiplayerEntry = rememberMultiplayerEntry(profile.isConfirmed)
    val isShowMultiplayer = multiplayerEntry.isVisible
    val nav = rememberNavController()
    val ceremony = rememberBadgeCeremonyState()
    val audio =
        rememberGameMusicEffect(
            gameViewModel = gameViewModel,
            state = state,
            isMusicEnabled = preferences.isMusicEnabled,
            isMultiplayerVisible = isShowMultiplayer,
        )
    val promptVoice = rememberPromptVoice(isEnabled = preferences.isReadAloudEnabled, audio = audio)
    GameLifecycleEffect(gameViewModel)
    // The first start asks for the profile on Home; a game restored after an update finishes first.
    val isProfileSetup = !profile.isConfirmed && !isShowMultiplayer && state.route == AppRoute.Home
    if (!isShowMultiplayer && !isProfileSetup) GameNavigationEffect(state.route, nav, gameViewModel::openPage)
    var isConfirm by rememberSaveable { mutableStateOf(false) }
    PauseMenuEffect(gameViewModel, isConfirm)
    KeepScreenOnEffect(!isShowMultiplayer && state.isCanvasOpen && !state.isResumeHeld)
    CompositionLocalProvider(
        LocalWrongGuessSound provides audio.onWrongGuess,
        LocalJourneySounds provides audio.journey,
        LocalPromptVoice provides promptVoice,
    ) {
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            if (isShowMultiplayer) {
                MultiplayerContent(gameViewModel, audio.onConnectionDefeat, multiplayerEntry.leave)
            } else if (isProfileSetup) {
                ProfileSetupScreen(initial = profile.profile, onConfirm = { profile.save(it) })
            } else {
                GameNavigationHost(
                    nav = nav,
                    gameViewModel = gameViewModel,
                    highScores = scores.current,
                    preferences = preferences,
                    actions =
                        AppActions(
                            onQuickGame = { game ->
                                preferences.onFormat(game.format)
                                localPlay.start(game, gameViewModel, profile)
                            },
                            onReplay = { localPlay.start(state.quickGame, gameViewModel, profile) },
                            onHighScores = { isShowHighScores = true },
                            onExit = { isConfirm = true },
                            onTogether = multiplayerEntry.request,
                            onProfileSave = profile::save,
                            homePages = HomePages(current = homePage, onOpen = { homePage = it }),
                        ),
                )
            }
        }
    }
    // Register after NavHost so Back always follows the session's explicit policy.
    if (!isShowMultiplayer) GameBackHandler(state, gameViewModel) { isConfirm = true }
    PauseDialogs(state = state, viewModel = gameViewModel, isMenuOpen = isConfirm) { isConfirm = it }
    // The picture journey keeps its pictures in view and explains a missing model itself.
    val isErrorShown = !isShowMultiplayer && state.route != AppRoute.Journey
    if (state.error != null && isErrorShown) ModelErrorDialog(state, gameViewModel)
    LocalPlayDialogs(
        localPlay = localPlay,
        profile = profile,
        gameViewModel = gameViewModel,
        timePercent = preferences.timePercent,
    )
    HighScoresOverlay(scores = scores, state = state, isShown = isShowHighScores, onFormat = preferences.onFormat) {
        isShowHighScores = false
    }
    BadgeCeremonyHost(
        state = ceremony,
        stage =
            ceremonyStage(
                gameViewModel = gameViewModel,
                state = state,
                isNearby = isShowMultiplayer,
                isProfileSetup = isProfileSetup,
            ),
        audio = audio,
        isCovered = isResultsCovered(isHighScores = isShowHighScores, isConfirm = isConfirm, localPlay = localPlay),
        stats = preferences.stats,
    )
}

// The dialogs over the results count from the moment they are asked for, before their windows take the focus.
private fun isResultsCovered(isHighScores: Boolean, isConfirm: Boolean, localPlay: LocalPlay): Boolean =
    isHighScores || isConfirm || localPlay.isSettingUp

@Composable
private fun MultiplayerContent(
    gameViewModel: GameViewModel,
    onConnectionDefeat: (String) -> Unit,
    onExit: () -> Unit,
) {
    Surface(Modifier.fillMaxSize().windowInsetsPadding(gameInsets())) {
        MultiplayerRoute(gameViewModel, onConnectionDefeat, onExit)
    }
}

@Composable
private fun HighScoresOverlay(
    scores: GameScores,
    state: GameState,
    isShown: Boolean,
    onFormat: (GameFormat) -> Unit,
    onDismiss: () -> Unit,
) {
    if (isShown) {
        HighScoresDialog(
            entries = scores.current,
            legacyEntries = scores.legacy,
            streakMode = state.gameMode.takeIf { state.isAllYouCanDraw },
            // The results of a game show its own scores. Home has those of both games.
            formats = ScoreFormats(!state.isLoading, onFormat).takeIf { state.route == AppRoute.Home },
            onClose = onDismiss,
        )
    }
}

@Composable
private fun ModelErrorDialog(state: GameState, gameViewModel: GameViewModel) {
    // state.error keeps the technical cause for tests and diagnostics; players get a translated explanation.
    // Demo mode never recognizes drawings, so store builds do not offer it.
    val isDemoOffered = state.isDemoAllowed && BuildConfig.DEBUG
    DoodleDialog(
        title = stringResource(R.string.error_title),
        onDismiss = {},
        parts =
            DialogParts(
                icon = {
                    DialogIcon(
                        Icons.Rounded.ErrorOutline,
                        container = MaterialTheme.colorScheme.errorContainer,
                        content = MaterialTheme.colorScheme.onErrorContainer,
                    )
                },
                buttons = {
                    val retry = DialogAction(text = stringResource(R.string.retry), onClick = gameViewModel::retry)
                    val home = DialogAction(text = stringResource(R.string.home), onClick = gameViewModel::home)
                    if (isDemoOffered) {
                        DialogButtonColumn(
                            retry,
                            DialogAction(
                                text = stringResource(R.string.continue_demo),
                                onClick = gameViewModel::continueInDemo,
                            ),
                            home,
                        )
                    } else {
                        DialogButtonColumn(retry, home)
                    }
                },
                dismissal = Dismissal.Never,
            ),
    ) {
        Text(stringResource(R.string.error_body), Modifier.fillMaxWidth(), textAlign = TextAlign.Center)
    }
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
private fun GameBackHandler(state: GameState, gameViewModel: GameViewModel, onExit: () -> Unit) {
    // The picture journey goes back through its own screens first.
    BackHandler(state.route != AppRoute.Home && state.route != AppRoute.Journey) {
        when {
            state.isPractice -> gameViewModel.practice(null)
            state.route == AppRoute.Game -> onExit()
            else -> gameViewModel.home()
        }
    }
}
