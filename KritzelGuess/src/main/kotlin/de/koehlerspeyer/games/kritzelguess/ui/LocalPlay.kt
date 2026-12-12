/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import de.koehlerspeyer.games.kritzelguess.R
import de.koehlerspeyer.games.kritzelguess.data.PlayerRepository
import de.koehlerspeyer.games.kritzelguess.game.AppRoute
import de.koehlerspeyer.games.kritzelguess.game.GameViewModel
import de.koehlerspeyer.games.kritzelguess.game.lineup

/**
 * Starts local games for Player 1. All you can draw is solo and starts at once; Points challenge first asks who joins.
 * Home also opens the profile editor here. Which dialog is open survives rotation.
 */
@Stable
internal class LocalPlay(isGuestSetup: Boolean = false, isProfileEdit: Boolean = false) {
    var isGuestSetup by mutableStateOf(isGuestSetup)
    var isProfileEdit by mutableStateOf(isProfileEdit)

    fun start(gameViewModel: GameViewModel, profile: ProfileState, fallbackName: String) {
        if (!profile.isConfirmed) {
            // After an update restored a game, its Play Again leads Home, where the profile page asks first; the
            // restored game itself always finishes.
            gameViewModel.home()
        } else if (gameViewModel.state.value.isAllYouCanDraw) {
            gameViewModel.playAgain(listOf(profile.currentName(fallbackName)))
        } else {
            isGuestSetup = true
        }
    }

    companion object {
        val Saver =
            listSaver<LocalPlay, Boolean>(
                save = { listOf(it.isGuestSetup, it.isProfileEdit) },
                restore = { LocalPlay(isGuestSetup = it[0], isProfileEdit = it[1]) },
            )
    }
}

@Composable internal fun rememberLocalPlay(): LocalPlay = rememberSaveable(saver = LocalPlay.Saver) { LocalPlay() }

@Composable
internal fun LocalPlayDialogs(localPlay: LocalPlay, profile: ProfileState, gameViewModel: GameViewModel) {
    val isHome = gameViewModel.state.collectAsStateWithLifecycle().value.route == AppRoute.Home
    // The editor belongs to Home: a game that starts closes it unsaved.
    LaunchedEffect(isHome) { if (!isHome) localPlay.isProfileEdit = false }
    if (localPlay.isGuestSetup) {
        GuestSetup(profile) { players ->
            localPlay.isGuestSetup = false
            if (players != null) gameViewModel.playAgain(players)
        }
    }
    if (localPlay.isProfileEdit && isHome) {
        ProfileDialog(
            profile = profile.profile,
            onSave = { draft -> if (profile.save(draft)) localPlay.isProfileEdit = false },
            onDismiss = { localPlay.isProfileEdit = false },
        )
    }
}

// Reports the confirmed lineup, or null when the player cancels.
@Composable
private fun GuestSetup(profile: ProfileState, onDone: (List<String>?) -> Unit) {
    val context = LocalContext.current
    val repository = remember(context) { PlayerRepository(context) }
    val saved = remember(repository) { repository.load() }
    val fallbackName = stringResource(R.string.player_number, 1)
    PlayerSetupDialog(
        initial = saved,
        playerOne = profile.profile,
        onConfirm = { setup ->
            repository.save(setup)
            onDone(setup.lineup(profile.currentName(fallbackName)))
        },
        onDismiss = { onDone(null) },
    )
}
