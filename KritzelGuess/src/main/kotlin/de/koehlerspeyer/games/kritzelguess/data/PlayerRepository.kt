/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.data

import android.content.Context
import androidx.core.content.edit
import de.koehlerspeyer.games.kritzelguess.game.MAX_GUESTS
import de.koehlerspeyer.games.kritzelguess.game.MAX_PLAYERS
import de.koehlerspeyer.games.kritzelguess.game.MAX_PLAYER_NAME_LENGTH
import de.koehlerspeyer.games.kritzelguess.game.PlayerSetup
import de.koehlerspeyer.games.kritzelguess.multiplayer.PlayerSymbol

/**
 * Player 1 is the person who owns this device. Their name and symbol are the same in solo, pass-and-play and nearby
 * games, and their statistics and badges belong to this profile.
 */
internal data class PlayerProfile(val name: String, val symbol: PlayerSymbol)

internal class PlayerRepository(context: Context) {
    private val preferences = context.applicationContext.getSharedPreferences(PREFERENCES_NAME, 0)

    // Older versions created the players file, so the first-start answer needs its own file.
    private val profileState = context.applicationContext.getSharedPreferences(PROFILE_PREFERENCES_NAME, 0)

    /** The guests of the last pass-and-play game. */
    fun load() =
        PlayerSetup(
            count = preferences.getInt(COUNT_KEY, 1).coerceIn(minimumValue = 1, maximumValue = MAX_PLAYERS),
            guests = List(MAX_GUESTS) { index -> savedName(index + 1) },
        )

    fun save(setup: PlayerSetup) {
        require(setup.activeGuests.all { it.isNotBlank() })
        preferences.edit {
            putInt(COUNT_KEY, setup.count)
            setup.guests.forEachIndexed { index, name -> putString(nameKey(index + 1), clean(name)) }
        }
    }

    /** The name is blank only until the first-start page saves the profile. */
    fun profile() =
        PlayerProfile(name = savedName(0), symbol = PlayerSymbol.fromSaved(preferences.getString(SYMBOL_KEY, null)))

    /** Installs from before the first-start page see it once, filled in with the name and symbol they already had. */
    fun isProfileConfirmed(): Boolean = profileState.getBoolean(CONFIRMED_KEY, false)

    fun saveProfile(profile: PlayerProfile) {
        val name = clean(profile.name)
        require(name.isNotBlank())
        preferences.edit {
            putString(nameKey(0), name)
            putString(SYMBOL_KEY, profile.symbol.name)
        }
        profileState.edit { putBoolean(CONFIRMED_KEY, true) }
    }

    private fun savedName(index: Int) = clean(preferences.getString(nameKey(index), "").orEmpty())

    private fun clean(name: String) = name.trim().take(MAX_PLAYER_NAME_LENGTH)

    private fun nameKey(index: Int) = "name_$index"

    companion object {
        const val PREFERENCES_NAME = "players"
        const val PROFILE_PREFERENCES_NAME = "profile"
        const val CONFIRMED_KEY = "confirmed"
        private const val COUNT_KEY = "count"

        // Older versions used the symbol only in nearby games; the key stays so their choice carries over.
        private const val SYMBOL_KEY = "nearby_symbol"
    }
}
