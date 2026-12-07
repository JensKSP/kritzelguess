/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.edit
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.navigation.NavHostController
import de.koehlerspeyer.games.kritzelguess.data.HighScoreEntry
import de.koehlerspeyer.games.kritzelguess.data.HighScoreRepository
import de.koehlerspeyer.games.kritzelguess.data.HighScoreTable
import de.koehlerspeyer.games.kritzelguess.game.AppRoute
import de.koehlerspeyer.games.kritzelguess.game.GamePhase
import de.koehlerspeyer.games.kritzelguess.game.GameState
import de.koehlerspeyer.games.kritzelguess.game.GameViewModel

@Composable
internal fun rememberHomePreferences(gameViewModel: GameViewModel): HomePreferences {
    val context = LocalContext.current
    val musicPreferences = remember { context.getSharedPreferences("audio", 0) }
    val experiencePreferences = remember { context.getSharedPreferences("experience", 0) }
    var isMusicEnabled by remember { mutableStateOf(musicPreferences.getBoolean("music_enabled", true)) }
    var autoAdvanceSeconds by remember {
        mutableIntStateOf(
            experiencePreferences.getInt("auto_advance_seconds", 0).takeIf { it in AUTO_ADVANCE_DELAYS } ?: 0,
        )
    }
    return HomePreferences(
        onDuration = gameViewModel::setRoundDuration,
        onFormat = gameViewModel::setFormat,
        onMode = gameViewModel::setGameMode,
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
    )
}

@Composable
internal fun GameMusicEffect(state: GameState, isMusicEnabled: Boolean) {
    val context = LocalContext.current
    // DisposableEffect owns this controller for the lifetime of the composition.
    @Suppress("MissingUseCall") val music = remember { GameMusicController(context) }
    DisposableEffect(music) { onDispose { music.close() } }
    LaunchedEffect(
        state.route,
        state.phase,
        state.isPaused,
        state.sessionId,
        state.roundResults.size,
        isMusicEnabled,
    ) {
        music.update(state, isMusicEnabled)
    }
}

internal data class GameScores(val current: List<HighScoreEntry>, val legacy: List<HighScoreEntry>)

@Composable
internal fun rememberGameScores(state: GameState): GameScores {
    val context = LocalContext.current
    val streakDifficulty = state.selectedModel.takeIf { state.isAllYouCanDraw }
    val highScoreRepository = remember(streakDifficulty) { HighScoreRepository(context, streakDifficulty) }
    val legacy = remember(highScoreRepository) { highScoreRepository.loadLegacy() }
    var highScores by remember(highScoreRepository) { mutableStateOf(highScoreRepository.load()) }
    var handledSession by rememberSaveable { mutableLongStateOf(-1L) }
    val isFinished = state.phase == GamePhase.GameComplete || state.isAllYouCanDraw && state.areAllTurnsFinished
    LaunchedEffect(isFinished, state.sessionId) {
        if (isFinished && state.sessionId != handledSession) {
            HighScoreTable.completedPlayerEntries(state).forEach { entry ->
                if (HighScoreTable.qualifies(highScores, entry.score)) {
                    highScores = highScoreRepository.submit(entry.name, entry.score, entry.details)
                }
            }
            handledSession = state.sessionId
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
        }
    }
}

@Composable
internal fun GameNavigationEffect(route: AppRoute, nav: NavHostController) {
    LaunchedEffect(route) {
        if (nav.currentDestination?.route != route.name) {
            nav.navigate(route.name) {
                popUpTo(nav.graph.id) { inclusive = true }
                launchSingleTop = true
            }
        }
    }
}
