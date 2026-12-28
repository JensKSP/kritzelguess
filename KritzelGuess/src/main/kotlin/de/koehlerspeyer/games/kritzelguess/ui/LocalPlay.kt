/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import de.koehlerspeyer.games.kritzelguess.R
import de.koehlerspeyer.games.kritzelguess.data.PlayPreferences
import de.koehlerspeyer.games.kritzelguess.data.PlayerRepository
import de.koehlerspeyer.games.kritzelguess.game.GameMode
import de.koehlerspeyer.games.kritzelguess.game.GameState
import de.koehlerspeyer.games.kritzelguess.game.GameViewModel
import de.koehlerspeyer.games.kritzelguess.game.PlayerSetup
import de.koehlerspeyer.games.kritzelguess.game.lineup

internal data class LocalGameChoice(
    val game: QuickGame,
    val mode: GameMode,
    val timePercent: Int,
    val isReady: Boolean,
)

internal fun GameState.localGameChoice(timePercent: Int, mode: GameMode = gameMode, game: QuickGame = quickGame) =
    LocalGameChoice(game = game, mode = mode, timePercent = timePercent, isReady = !isLoading && error == null)

/** Every quick game asks for the difficulty before it starts, including on Play Again. */
@Stable
internal class LocalPlay(setup: QuickGame? = null) {
    /** The game that is being set up. */
    var setup by mutableStateOf(setup)

    val isSettingUp
        get() = setup != null

    fun start(game: QuickGame, gameViewModel: GameViewModel, profile: ProfileState) {
        if (!profile.isConfirmed) {
            // After an update restored a game, its Play Again leads Home, where the profile page asks first; the
            // restored game itself always finishes.
            gameViewModel.home()
        } else {
            setup = game
        }
    }

    companion object {
        val Saver =
            Saver<LocalPlay, String>(
                save = { it.setup?.name.orEmpty() },
                restore = { name -> LocalPlay(QuickGame.entries.find { it.name == name }) },
            )
    }
}

@Composable internal fun rememberLocalPlay(): LocalPlay = rememberSaveable(saver = LocalPlay.Saver) { LocalPlay() }

@Composable
internal fun LocalPlayDialogs(
    localPlay: LocalPlay,
    profile: ProfileState,
    gameViewModel: GameViewModel,
    timePercent: Int,
) {
    val game = localPlay.setup ?: return
    val context = LocalContext.current
    val repository = remember(context) { PlayerRepository(context) }
    val state by gameViewModel.state.collectAsStateWithLifecycle()
    val preferences = remember(context) { PlayPreferences(context) }
    // A previous game's checkpoint can predate the most recently confirmed replay.
    val mode = remember(preferences, state.format) { preferences.savedMode(state.format) } ?: state.gameMode
    val saved = remember(repository, game) { if (game == QuickGame.TURNS) repository.load() else PlayerSetup() }
    val fallbackName = stringResource(R.string.player_number, 1)
    PlayerSetupDialog(
        initial = saved,
        playerOne = profile.profile,
        game = state.localGameChoice(timePercent = timePercent, mode = mode, game = game),
        onConfirm = { setup, selected ->
            if (game == QuickGame.TURNS) repository.save(setup)
            preferences.saveMode(state.format, selected)
            localPlay.setup = null
            gameViewModel.playAgain(setup.lineup(profile.currentName(fallbackName)), selected)
        },
        onDismiss = { localPlay.setup = null },
    )
}
