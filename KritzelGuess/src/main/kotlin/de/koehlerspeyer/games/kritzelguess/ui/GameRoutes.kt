/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui

import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import de.koehlerspeyer.games.kritzelguess.BuildConfig
import de.koehlerspeyer.games.kritzelguess.data.HighScoreEntry
import de.koehlerspeyer.games.kritzelguess.game.AppRoute
import de.koehlerspeyer.games.kritzelguess.game.GameViewModel
import de.koehlerspeyer.games.kritzelguess.ui.campaign.CampaignHost

@Composable
internal fun GameNavigationHost(
    nav: NavHostController,
    gameViewModel: GameViewModel,
    highScores: List<HighScoreEntry>,
    preferences: HomePreferences,
    actions: AppActions,
) {
    // NavHost caches its graph builder. Keep changing inputs in stable holders and
    // read them inside each destination's composition, rather than capturing snapshots.
    val currentViewModel = rememberUpdatedState(gameViewModel)
    val currentHighScores = rememberUpdatedState(highScores)
    val currentPreferences = rememberUpdatedState(preferences)
    val currentActions = rememberUpdatedState(actions)
    NavHost(nav, startDestination = AppRoute.Home.name, modifier = Modifier.safeDrawingPadding()) {
        gameRoutes(
            gameViewModel = currentViewModel,
            highScores = currentHighScores,
            preferences = currentPreferences,
            actions = currentActions,
        )
    }
}

internal fun NavGraphBuilder.gameRoutes(
    gameViewModel: State<GameViewModel>,
    highScores: State<List<HighScoreEntry>>,
    preferences: State<HomePreferences>,
    actions: State<AppActions>,
) {
    homeRoute(gameViewModel, preferences, actions)
    composable(AppRoute.Help.name) {
        val viewModel by gameViewModel
        val state by viewModel.state.collectAsStateWithLifecycle()
        HowToPlayScreen(isDemo = state.isDemo, isAllYouCanDraw = state.isAllYouCanDraw, onBack = viewModel::home)
    }
    composable(AppRoute.About.name) { AboutScreen(gameViewModel.value::home) }
    composable(AppRoute.Profile.name) {
        val viewModel by gameViewModel
        val state by viewModel.state.collectAsStateWithLifecycle()
        val profile = rememberSaveableStateHolder()
        if (state.isPractice) {
            PracticeScreen(state, viewModel)
        } else {
            // Keep the selected picture, filters and scroll position while the canvas takes the whole screen.
            profile.SaveableStateProvider("profile") {
                val current by preferences
                ProfileScreen(
                    profile = current.profile,
                    stats = current.stats,
                    onSave = actions.value.onProfileSave,
                    onBack = viewModel::home,
                    onPractice = viewModel::practice,
                )
            }
        }
    }
    journeyRoute(gameViewModel)
    composable(AppRoute.Game.name) {
        val viewModel by gameViewModel
        val currentActions by actions
        GameScreen(
            viewModel = viewModel,
            highScores = highScores.value,
            autoAdvanceSeconds = preferences.value.autoAdvanceSeconds,
            onReplay = currentActions.onPlay,
            navigation =
                GameNavigation(
                    onExit = currentActions.onExit,
                    onHighScores = currentActions.onHighScores,
                ),
        )
    }
}

private fun NavGraphBuilder.homeRoute(
    gameViewModel: State<GameViewModel>,
    preferences: State<HomePreferences>,
    actions: State<AppActions>,
) {
    composable(AppRoute.Home.name) {
        val viewModel by gameViewModel
        val state by viewModel.state.collectAsStateWithLifecycle()
        val currentActions by actions
        HomeScreen(
            state = state,
            actions =
                HomeActions(
                    onPlay = currentActions.onPlay,
                    onHelp = { viewModel.openPage(AppRoute.Help) },
                    onAbout = { viewModel.openPage(AppRoute.About) },
                    onHighScores = currentActions.onHighScores,
                    onTogether = currentActions.onTogether,
                    onProfile = { viewModel.openPage(AppRoute.Profile) },
                    onJourney = { viewModel.openPage(AppRoute.Journey) }.takeIf { BuildConfig.DEBUG },
                ),
            preferences = preferences.value,
        )
    }
}

// A store release must not show a journey with a single finished stop. Home offers it only where this page exists.
private fun NavGraphBuilder.journeyRoute(gameViewModel: State<GameViewModel>) {
    if (BuildConfig.DEBUG) composable(AppRoute.Journey.name) { CampaignHost(gameViewModel.value) }
}
