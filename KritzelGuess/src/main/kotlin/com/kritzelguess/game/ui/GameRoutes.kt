/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package com.kritzelguess.game.ui

import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import com.kritzelguess.game.data.HighScoreEntry
import com.kritzelguess.game.game.AppRoute
import com.kritzelguess.game.game.GameState
import com.kritzelguess.game.game.GameViewModel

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
                ),
            preferences = preferences,
        )
    }
    composable(AppRoute.Help.name) { HowToPlayScreen(state.isDemo, gameViewModel::home) }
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
