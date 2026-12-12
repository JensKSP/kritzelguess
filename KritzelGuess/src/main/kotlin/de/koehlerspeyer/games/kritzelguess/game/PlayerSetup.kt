/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.game

import de.koehlerspeyer.games.kritzelguess.multiplayer.LobbyWire
import de.koehlerspeyer.games.kritzelguess.multiplayer.NearbyLimits

internal const val MAX_PLAYERS = 4
internal const val MAX_GUESTS = MAX_PLAYERS - 1
internal const val MAX_PLAYER_NAME_LENGTH = 16

/**
 * Who joins Player 1 in a pass-and-play game. Player 1 comes from the profile and never changes here. All guest slots
 * are kept so lowering the count never discards a saved name.
 */
internal data class PlayerSetup(val count: Int = 1, val guests: List<String> = List(MAX_GUESTS) { "" }) {
    init {
        require(count in 1..MAX_PLAYERS && guests.size == MAX_GUESTS)
    }

    val activeGuests
        get() = guests.take(count - 1)
}

/** The local game's players in turn order: Player 1 first, then the active guests. */
internal fun PlayerSetup.lineup(playerOne: String): List<String> = listOf(playerOne) + activeGuests

/**
 * Keeps at most [MAX_PLAYER_NAME_LENGTH] characters as people see them, and no more bytes than a nearby name, so typing
 * never splits an emoji or separates an accent from its letter. Every name field, saved player and high score uses this
 * limit. Spaces stay while typing; names are trimmed when they are saved.
 */
internal fun limitPlayerName(value: String): String =
    LobbyWire.cutName(value, maxBytes = NearbyLimits.NAME_BYTES, maxCharacters = MAX_PLAYER_NAME_LENGTH)
