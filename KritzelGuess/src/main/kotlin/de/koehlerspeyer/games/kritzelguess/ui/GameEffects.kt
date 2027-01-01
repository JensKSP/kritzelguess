/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui

import android.app.Activity
import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.core.content.edit
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import de.koehlerspeyer.games.kritzelguess.data.HighScoreEntry
import de.koehlerspeyer.games.kritzelguess.data.HighScoreRepository
import de.koehlerspeyer.games.kritzelguess.data.PlayPreferences
import de.koehlerspeyer.games.kritzelguess.game.AppRoute
import de.koehlerspeyer.games.kritzelguess.game.GameState
import de.koehlerspeyer.games.kritzelguess.game.GameViewModel
import de.koehlerspeyer.games.kritzelguess.game.RoundOutcome
import de.koehlerspeyer.games.kritzelguess.game.multiplayer.MultiplayerUiState
import de.koehlerspeyer.games.kritzelguess.game.multiplayer.MultiplayerViewModel
import de.koehlerspeyer.games.kritzelguess.multiplayer.MultiplayerLobbyState

@Composable
internal fun rememberHomePreferences(gameViewModel: GameViewModel): HomePreferences {
    val context = LocalContext.current
    val musicPreferences = remember { context.getSharedPreferences("audio", 0) }
    val experiencePreferences = remember { context.getSharedPreferences("experience", 0) }
    val playPreferences = remember(context) { PlayPreferences(context) }
    val timePercent by gameViewModel.timePercent.collectAsStateWithLifecycle()
    var isMusicEnabled by remember { mutableStateOf(musicPreferences.getBoolean("music_enabled", true)) }
    var isReadAloudEnabled by remember { mutableStateOf(musicPreferences.getBoolean("read_aloud", true)) }
    var autoAdvanceSeconds by remember {
        mutableIntStateOf(
            experiencePreferences.getInt("auto_advance_seconds", DEFAULT_AUTO_ADVANCE_SECONDS).takeIf {
                it in AUTO_ADVANCE_DELAYS
            } ?: DEFAULT_AUTO_ADVANCE_SECONDS,
        )
    }
    return HomePreferences(
        timePercent = timePercent,
        onTimePercent = { percent ->
            gameViewModel.setTimePercent(percent)
            playPreferences.timePercent = percent
        },
        onFormat = { format ->
            gameViewModel.setFormat(format)
            playPreferences.format = format
        },
        isMusicEnabled = isMusicEnabled,
        onMusicEnabled = { enabled ->
            isMusicEnabled = enabled
            musicPreferences.edit { putBoolean("music_enabled", enabled) }
        },
        autoAdvanceSeconds = autoAdvanceSeconds,
        onAutoAdvance = { seconds ->
            autoAdvanceSeconds = seconds
            experiencePreferences.edit { putInt("auto_advance_seconds", seconds) }
        },
        isReadAloudEnabled = isReadAloudEnabled,
        onReadAloud = { enabled ->
            isReadAloudEnabled = enabled
            musicPreferences.edit { putBoolean("read_aloud", enabled) }
        },
        stats = rememberPlayerStats(),
    )
}

@Composable
internal fun rememberGameMusicEffect(
    gameViewModel: GameViewModel,
    state: GameState,
    isMusicEnabled: Boolean,
    isMultiplayerVisible: Boolean = false,
    createMusic: (Context) -> GameMusicController = ::GameMusicController,
): GameAudioActions {
    val context = LocalContext.current
    val networkState = rememberNetworkAudioState(gameViewModel, isMultiplayerVisible || state.isNetworkGame)
    val multiplayer by rememberUpdatedState(networkState?.third)
    val isLoopAllowed = networkState?.run { isSessionMusicAllowed(first) } ?: true
    val sharedRound = networkState?.run { second.match }
    // The defeat cue ends with the defeat screen, also where no loop starts that would end it.
    val isDefeated =
        networkState?.run { multiplayerDefeatCueKey(second.match, second.isConnectionDefeat, first.selfId) } != null
    // DisposableEffect owns this controller for the lifetime of the composition.
    @Suppress("MissingUseCall") val music = remember { createMusic(context) }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    var resumes by remember { mutableIntStateOf(0) }
    DisposableEffect(music, lifecycle) {
        // Results and defeats that arrived while the app was stopped are in the ViewModels but not yet in this
        // composition.
        fun update() =
            music.setForeground(
                foreground = lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED),
                current = gameViewModel.state.value,
                currentDefeat = multiplayer?.currentDefeatKey(),
            )
        val observer = LifecycleEventObserver { _, event ->
            update()
            // After every observer of this resume has run, the next composition decides with the live state, also
            // about a cue deferred before leaving.
            if (event == Lifecycle.Event.ON_RESUME) resumes++
        }
        lifecycle.addObserver(observer)
        update()
        onDispose {
            lifecycle.removeObserver(observer)
            music.close()
        }
    }
    RoundCountdownEffect(
        state = state,
        sharedRound = sharedRound,
        clockOffsetMs = networkState?.run { second.clockOffsetMs } ?: 0,
        isDefeated = isDefeated,
        music = music,
    )
    LaunchedEffect(
        state.route,
        state.phase,
        state.isPaused,
        state.sessionId,
        state.roundResults.size,
        isMusicEnabled,
        isLoopAllowed,
        sharedRound?.matchId,
        sharedRound?.round?.number,
        sharedRound?.phase,
        sharedRound?.isPaused,
        isDefeated,
        resumes,
    ) {
        music.update(
            state = state,
            enabled = isMusicEnabled,
            isLoopAllowed = isLoopAllowed,
            sharedRound = sharedRound,
            isDefeated = isDefeated,
        )
    }
    return GameAudioActions(music)
}

// The lobby, the shared match and their controller while multiplayer shows or a network round runs.
@Composable
private fun rememberNetworkAudioState(
    gameViewModel: GameViewModel,
    isNetwork: Boolean,
): Triple<MultiplayerLobbyState, MultiplayerUiState, MultiplayerViewModel>? {
    if (!isNetwork) return null
    val controller = rememberMultiplayerController(gameViewModel)
    val lobby by controller.lobby.collectAsStateWithLifecycle()
    val shared by controller.state.collectAsStateWithLifecycle()
    return Triple(first = lobby, second = shared, third = controller)
}

private fun MultiplayerViewModel.currentDefeatKey(): String? =
    multiplayerDefeatCueKey(state.value.match, state.value.isConnectionDefeat, lobby.value.selfId)

/**
 * [isAudioBusy] reads as Compose state while a round-result or defeat cue plays, a call runs or another app has paused
 * the game's sounds for a moment; [isInterrupted] only for the call or the other app. [holdLoop] pauses the loop for a
 * badge ceremony, and [duckLoop] lowers it while the prompt is read aloud. [journey] plays the sounds of the picture
 * journey.
 */
internal data class GameAudioActions(
    val onConnectionDefeat: (String) -> Unit,
    val onWrongGuess: () -> Unit,
    val holdLoop: (Boolean) -> Unit = {},
    val isAudioBusy: () -> Boolean = { false },
    val isInterrupted: () -> Boolean = { false },
    val duckLoop: (Boolean) -> Unit = {},
    val journey: JourneySounds = JourneySounds(),
) {
    constructor(
        music: GameMusicController,
    ) : this(
        onConnectionDefeat = music::announceConnectionDefeat,
        onWrongGuess = music::wrongGuess,
        holdLoop = music::holdLoop,
        isAudioBusy = { music.currentCueResource != null || music.isInterrupted },
        isInterrupted = { music.isInterrupted },
        duckLoop = music::duckLoop,
        journey =
            JourneySounds(
                setLoop = music::setJourneyLoop,
                announce = music::announceJourneyResult,
                tick = music::countdownTick,
            ),
    )
}

internal val LocalWrongGuessSound = staticCompositionLocalOf<() -> Unit> { {} }

/**
 * [setLoop] plays the loop of a place in the picture journey, or the menu's with null. [announce] plays the melody for
 * how a drawing has ended, and null ends it. [tick] sounds in the last seconds for a drawing, a little higher in the
 * end.
 */
@Immutable
internal data class JourneySounds(
    val setLoop: (Int?) -> Unit = {},
    val announce: (RoundOutcome?) -> Unit = {},
    val tick: (Boolean) -> Unit = {},
)

internal val LocalJourneySounds = staticCompositionLocalOf { JourneySounds() }

internal data class GameScores(val current: List<HighScoreEntry>, val legacy: List<HighScoreEntry>)

@Composable
internal fun rememberGameScores(state: GameState): GameScores {
    val context = LocalContext.current
    val streakDifficulty = state.selectedModel.takeIf { state.isAllYouCanDraw }
    val highScoreRepository = remember(streakDifficulty) { HighScoreRepository(context, streakDifficulty) }
    val legacy = remember(highScoreRepository) { highScoreRepository.loadLegacy() }
    var highScores by remember(highScoreRepository) { mutableStateOf(highScoreRepository.load()) }
    val isFinished = state.areAllTurnsFinished
    LaunchedEffect(isFinished, state.sessionId) {
        if (!state.isNetworkGame && isFinished) {
            highScores = highScoreRepository.submitCompleted(state)
        }
    }
    return GameScores(highScores, legacy)
}

@Composable
internal fun GameLifecycleEffect(gameViewModel: GameViewModel) {
    val owner = LocalLifecycleOwner.current
    DisposableEffect(owner) {
        fun update() = gameViewModel.setResumed(owner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED))
        val observer = LifecycleEventObserver { _, _ -> update() }
        owner.lifecycle.addObserver(observer)
        update()
        onDispose {
            owner.lifecycle.removeObserver(observer)
            gameViewModel.setResumed(false)
            if ((owner as? Activity)?.isFinishing == true) gameViewModel.clearSavedSession()
        }
    }
}

/** Keeps the display awake during a local game, also while the device is handed to the next player. */
@Composable
internal fun KeepScreenOnEffect(isOn: Boolean) {
    val view = LocalView.current
    DisposableEffect(view, isOn) {
        val isPreviouslyOn = view.keepScreenOn
        if (isOn) view.keepScreenOn = true
        onDispose { view.keepScreenOn = isPreviouslyOn }
    }
}

/**
 * Shows [route]. After Android recreates the process, the new view model starts on Home; a page that was open then
 * comes back through [onRestorePage] instead of being replaced, so its screen keeps what it saved, such as an unsaved
 * profile edit.
 */
@Composable
internal fun GameNavigationEffect(route: AppRoute, nav: NavHostController, onRestorePage: (AppRoute) -> Unit) {
    var page by rememberSaveable { mutableStateOf<AppRoute?>(null) }
    var restoring by remember { mutableStateOf(page.takeIf { route == AppRoute.Home }) }
    LaunchedEffect(Unit) { restoring?.let(onRestorePage) }
    LaunchedEffect(route) {
        // Once the view model leaves Home, for the page or for anything else, it leads again.
        if (route != AppRoute.Home) restoring = null
        if (restoring == null) page = route.takeIf { it.isPage }
    }
    val shown = restoring ?: route
    LaunchedEffect(shown) {
        if (nav.currentDestination?.route != shown.name) {
            nav.navigate(shown.name) {
                popUpTo(nav.graph.id) { inclusive = true }
                launchSingleTop = true
            }
        }
    }
}
