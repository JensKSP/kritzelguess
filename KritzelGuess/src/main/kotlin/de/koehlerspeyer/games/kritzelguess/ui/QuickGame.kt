/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui

import androidx.annotation.StringRes
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AllInclusive
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.ui.graphics.vector.ImageVector
import de.koehlerspeyer.games.kritzelguess.R
import de.koehlerspeyer.games.kritzelguess.game.GameFormat
import de.koehlerspeyer.games.kritzelguess.game.GameState

/** The quick games on this device. Taking turns is the Points challenge for 2–4 players. */
internal enum class QuickGame(
    val format: GameFormat,
    @param:StringRes val title: Int,
    @param:StringRes val hint: Int,
    val icon: ImageVector,
) {
    POINTS(
        format = GameFormat.POINTS_CHALLENGE,
        title = R.string.points_challenge,
        hint = R.string.quick_points_hint,
        icon = Icons.Rounded.Timer,
    ),
    TURNS(
        format = GameFormat.POINTS_CHALLENGE,
        title = R.string.quick_turns,
        hint = R.string.quick_turns_hint,
        icon = Icons.Rounded.Groups,
    ),
    STREAK(
        format = GameFormat.ALL_YOU_CAN_DRAW,
        title = R.string.all_you_can_draw,
        hint = R.string.quick_streak_hint,
        icon = Icons.Rounded.AllInclusive,
    );

    /** The test tag of the game's card. */
    val tag = "quick_${name.lowercase()}"
}

/** The quick game that [GameState] plays, for Play Again. */
internal val GameState.quickGame
    get() =
        when {
            isAllYouCanDraw -> QuickGame.STREAK
            players.size > 1 -> QuickGame.TURNS
            else -> QuickGame.POINTS
        }
