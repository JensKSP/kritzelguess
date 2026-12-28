/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.game

import java.text.BreakIterator

internal const val MAX_PLAYERS = 4

/** Taking turns on one device needs somebody to take turns with. */
internal const val MIN_TURN_PLAYERS = 2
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
 * Keeps at most [MAX_PLAYER_NAME_LENGTH] UTF-16 units and cuts only between whole characters, so typing never splits an
 * emoji or separates an accent from its letter. Every name field, saved player and high score uses this limit.
 *
 * Units, not characters, because Android versions with older Unicode data split some scripts into more characters: a
 * name of 16 units is at most 16 characters and 48 UTF-8 bytes on every nearby device. Where the cut falls inside such
 * a script can still differ between versions, but a name that fits is never cut again, so other devices keep what the
 * typing device saved. Spaces stay while typing; names are trimmed when they are saved.
 */
internal fun limitPlayerName(value: String): String {
    if (value.length <= MAX_PLAYER_NAME_LENGTH) return value
    val end = BreakIterator.getCharacterInstance().apply { setText(value) }.preceding(MAX_PLAYER_NAME_LENGTH + 1)
    return value.substring(startIndex = 0, endIndex = end)
}
