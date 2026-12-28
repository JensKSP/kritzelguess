/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui

import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.windowInsetsPadding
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
import de.koehlerspeyer.games.kritzelguess.data.GameReset
import de.koehlerspeyer.games.kritzelguess.data.HighScoreEntry
import de.koehlerspeyer.games.kritzelguess.game.AppRoute
import de.koehlerspeyer.games.kritzelguess.game.GameViewModel
import de.koehlerspeyer.games.kritzelguess.ui.campaign.CampaignHost
import de.koehlerspeyer.games.kritzelguess.ui.campaign.WithHomeJourney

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
    NavHost(nav, startDestination = AppRoute.Home.name) {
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
    page(AppRoute.Help) {
        val viewModel by gameViewModel
        val state by viewModel.state.collectAsStateWithLifecycle()
        HowToPlayScreen(
            isDemo = state.isDemo,
            isAllYouCanDraw = state.isAllYouCanDraw,
            onBack = viewModel::home,
        )
    }
    page(AppRoute.About) { AboutScreen(gameViewModel.value::home) }
    page(AppRoute.Profile) {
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
    page(AppRoute.Game) {
        val viewModel by gameViewModel
        val currentActions by actions
        GameScreen(
            viewModel = viewModel,
            highScores = highScores.value,
            autoAdvanceSeconds = preferences.value.autoAdvanceSeconds,
            onReplay = currentActions.onReplay,
            navigation =
                GameNavigation(
                    onExit = currentActions.onExit,
                    onHighScores = currentActions.onHighScores,
                ),
        )
    }
}

// Every page keeps clear of the system bars and the camera. Only the journey paints behind them.
private fun NavGraphBuilder.page(route: AppRoute, content: @Composable () -> Unit) =
    composable(route.name) { Box(Modifier.fillMaxSize().windowInsetsPadding(gameInsets())) { content() } }

private fun NavGraphBuilder.homeRoute(
    gameViewModel: State<GameViewModel>,
    preferences: State<HomePreferences>,
    actions: State<AppActions>,
) {
    page(AppRoute.Home) {
        val viewModel by gameViewModel
        val state by viewModel.state.collectAsStateWithLifecycle()
        val currentActions by actions
        val openJourney = { viewModel.openPage(AppRoute.Journey) }
        val activity = LocalActivity.current
        WithHomeJourney(viewModel, openJourney) { journey ->
            HomeScreen(
                state = state,
                pages = currentActions.homePages,
                actions =
                    HomeActions(
                        onQuickGame = currentActions.onQuickGame,
                        onHelp = { viewModel.openPage(AppRoute.Help) },
                        onAbout = { viewModel.openPage(AppRoute.About) },
                        onHighScores = currentActions.onHighScores,
                        onTogether = currentActions.onTogether,
                        onProfile = { viewModel.openPage(AppRoute.Profile) },
                        onReset = { activity?.let(GameReset::restartAsNew) },
                        journey = journey,
                    ),
                preferences = preferences.value,
            )
        }
    }
}

private fun NavGraphBuilder.journeyRoute(gameViewModel: State<GameViewModel>) {
    composable(AppRoute.Journey.name) { CampaignHost(gameViewModel.value) }
}
