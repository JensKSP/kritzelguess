/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import de.koehlerspeyer.games.kritzelguess.R
import de.koehlerspeyer.games.kritzelguess.game.GameState

/** Home's own pages. They belong to Home, so a page such as About leads back to the one that opened it. */
internal enum class HomePage {
    START,
    QUICK_GAME,
    OPTIONS,
}

/** The page that Home shows, and the way to another one. */
internal data class HomePages(val current: HomePage = HomePage.START, val onOpen: (HomePage) -> Unit = {})

/**
 * Home. Its first page only asks what to play, with a picture on every door, so children who cannot read find their
 * way. Everything else is one step behind a door, the player or the options.
 */
@Composable
internal fun HomeScreen(
    state: GameState,
    pages: HomePages,
    actions: HomeActions,
    preferences: HomePreferences,
) {
    val back = { pages.onOpen(HomePage.START) }
    BackHandler(enabled = pages.current != HomePage.START, onBack = back)
    when (pages.current) {
        HomePage.START ->
            StartPage(
                state = state,
                topBar = { StartTopBar(state = state, pages = pages, actions = actions, preferences = preferences) },
                doors = { isShort ->
                    HomeDoors(state = state, actions = actions, isShort = isShort) {
                        pages.onOpen(HomePage.QUICK_GAME)
                    }
                },
            )
        HomePage.QUICK_GAME -> QuickGamePage(state, actions, back)
        HomePage.OPTIONS -> OptionsPage(preferences, actions, back)
    }
}

private val WIDE_PAGE_PADDING = PaddingValues(horizontal = 28.dp, vertical = 12.dp)
private val TALL_PAGE_PADDING = PaddingValues(horizontal = 18.dp, vertical = 8.dp)
private val HOME_MAX_WIDTH = 1440.dp
private val TALL_PHONE = 760.dp

@Composable
private fun StartPage(state: GameState, topBar: @Composable () -> Unit, doors: @Composable (isShort: Boolean) -> Unit) {
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val width = maxWidth
        val height = maxHeight
        if (width >= 840.dp && width > height) {
            // Desktop windows and big tablets get a bigger logo instead of a phone-sized one in a wide field.
            val hero = if (width >= 1100.dp && height >= 680.dp) HeroSize.Huge else HeroSize.Large
            Column(
                Modifier.fillMaxSize().padding(WIDE_PAGE_PADDING),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                topBar()
                Row(
                    Modifier.weight(1f).widthIn(max = HOME_MAX_WIDTH),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(48.dp),
                ) {
                    HomeHero(size = hero, modifier = Modifier.weight(1f).fillMaxHeight())
                    FillingScrollColumn(Modifier.weight(1f).fillMaxHeight()) { doors(false) }
                }
            }
        } else {
            Column(Modifier.fillMaxSize().padding(TALL_PAGE_PADDING)) {
                topBar()
                FillingScrollColumn(Modifier.weight(1f), verticalArrangement = Arrangement.SpaceEvenly) {
                    HomeHero(size = portraitHero(width = width, height = height, state = state))
                    doors(height < TALL_PHONE)
                }
            }
        }
    }
}

private fun portraitHero(width: Dp, height: Dp, state: GameState) =
    when {
        width >= 600.dp -> HeroSize.Large
        height < TALL_PHONE || state.isDemo && !state.isLoading -> HeroSize.Compact
        else -> HeroSize.Small
    }

// The player and the options sit in the corners, apart from the games.
@Composable
private fun StartTopBar(state: GameState, pages: HomePages, actions: HomeActions, preferences: HomePreferences) {
    Row(
        Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // A long name may take all the room up to the options.
        Box(Modifier.weight(1f)) {
            HomeProfileButton(
                profile = preferences.profile,
                hasNewBadges = preferences.stats.unseen.isNotEmpty(),
                onClick = actions.onProfile,
                // While recognition loads a game may be starting, and it keeps the name it started with.
                enabled = !state.isLoading,
            )
        }
        RoundButton(
            icon = Icons.Rounded.Settings,
            description = stringResource(R.string.options),
            onClick = { pages.onOpen(HomePage.OPTIONS) },
            tag = "options_button",
        )
    }
}
