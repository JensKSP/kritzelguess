/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import de.koehlerspeyer.games.kritzelguess.data.PlayerProfile
import de.koehlerspeyer.games.kritzelguess.game.GameState
import de.koehlerspeyer.games.kritzelguess.multiplayer.PlayerSymbol
import de.koehlerspeyer.games.kritzelguess.ui.theme.KritzelGuessTheme

/** Home with its own pages, as the app shows it, but without the app around it. */
@Composable
internal fun HomeStage(
    state: GameState,
    actions: HomeActions,
    preferences: HomePreferences = homePreferences(),
    firstPage: HomePage = HomePage.START,
) {
    var page by remember { mutableStateOf(firstPage) }
    KritzelGuessTheme {
        HomeScreen(
            state = state,
            pages = HomePages(current = page, onOpen = { page = it }),
            actions = actions,
            preferences = preferences,
        )
    }
}

/** Preferences that nobody stores, for a player with a long name. */
internal fun homePreferences() =
    HomePreferences(
        onFormat = {},
        timePercent = 100,
        onTimePercent = {},
        isMusicEnabled = true,
        onMusicEnabled = {},
        autoAdvanceSeconds = DEFAULT_AUTO_ADVANCE_SECONDS,
        onAutoAdvance = {},
        profile = PlayerProfile(name = "Maximilian", symbol = PlayerSymbol.STAG),
    )
