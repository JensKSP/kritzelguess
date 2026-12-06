/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.game

internal const val MAX_PLAYERS = 4
internal const val MAX_PLAYER_NAME_LENGTH = 16

/** Keep all four slots so lowering the count never discards a saved name. */
internal data class PlayerSetup(val count: Int = 1, val names: List<String> = List(MAX_PLAYERS) { "" }) {
    init {
        require(count in 1..MAX_PLAYERS && names.size == MAX_PLAYERS)
    }

    val activeNames
        get() = names.take(count)
}
