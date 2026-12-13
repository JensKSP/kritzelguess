/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui

import de.koehlerspeyer.games.kritzelguess.R
import de.koehlerspeyer.games.kritzelguess.game.RoundOutcome

internal enum class GameMusicTrack {
    MENU,
    GAMEPLAY,
}

internal val GameMusicTrack.resourceId: Int
    get() =
        when (this) {
            GameMusicTrack.MENU -> R.raw.menu_music
            GameMusicTrack.GAMEPLAY -> R.raw.gameplay_music
        }

internal val RoundOutcome.cueResource: Int
    get() = if (this == RoundOutcome.RECOGNIZED) R.raw.round_success else R.raw.round_failure
