/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui

import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import de.koehlerspeyer.games.kritzelguess.data.HighScoreEntry
import de.koehlerspeyer.games.kritzelguess.game.AppRoute
import de.koehlerspeyer.games.kritzelguess.game.GameState
import de.koehlerspeyer.games.kritzelguess.game.GameViewModel

@Composable
internal fun GameNavigationHost(
    nav: NavHostController,
    gameViewModel: GameViewModel,
    highScores: List<HighScoreEntry>,
    preferences: HomePreferences,
    actions: AppActions,
) {
    val state by gameViewModel.state.collectAsStateWithLifecycle()
    NavHost(nav, startDestination = AppRoute.Home.name, modifier = Modifier.safeDrawingPadding()) {
        gameRoutes(
            state = state,
            gameViewModel = gameViewModel,
            highScores = highScores,
            preferences = preferences,
            actions = actions,
        )
    }
}

internal fun NavGraphBuilder.gameRoutes(
    state: GameState,
    gameViewModel: GameViewModel,
    highScores: List<HighScoreEntry>,
    preferences: HomePreferences,
    actions: AppActions,
) {
    composable(AppRoute.Home.name) {
        HomeScreen(
            state = state,
            actions =
                HomeActions(
                    onPlay = actions.onPlay,
                    onHelp = gameViewModel::help,
                    onAbout = gameViewModel::about,
                    onHighScores = actions.onHighScores,
                    onTogether = actions.onTogether,
                ),
            preferences = preferences,
        )
    }
    composable(AppRoute.Help.name) {
        HowToPlayScreen(isDemo = state.isDemo, isAllYouCanDraw = state.isAllYouCanDraw, onBack = gameViewModel::home)
    }
    composable(AppRoute.About.name) { AboutScreen(gameViewModel::home) }
    composable(AppRoute.Game.name) {
        GameScreen(
            viewModel = gameViewModel,
            highScores = highScores,
            autoAdvanceSeconds = preferences.autoAdvanceSeconds,
            onReplay = actions.onPlay,
            navigation =
                GameNavigation(
                    onExit = actions.onExit,
                    onHighScores = actions.onHighScores,
                ),
        )
    }
}
