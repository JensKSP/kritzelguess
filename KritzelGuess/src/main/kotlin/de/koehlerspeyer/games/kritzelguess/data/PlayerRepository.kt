/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.data

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import de.koehlerspeyer.games.kritzelguess.game.MAX_GUESTS
import de.koehlerspeyer.games.kritzelguess.game.MAX_PLAYERS
import de.koehlerspeyer.games.kritzelguess.game.PlayerSetup
import de.koehlerspeyer.games.kritzelguess.game.limitPlayerName
import de.koehlerspeyer.games.kritzelguess.multiplayer.PlayerSymbol

/**
 * Player 1 is the person who owns this device. Their name and symbol are the same in solo, pass-and-play and nearby
 * games, and their statistics and badges belong to this profile.
 */
internal data class PlayerProfile(val name: String, val symbol: PlayerSymbol)

/**
 * Player 1's name as Home, games and the lobby all show it: no control characters, trimmed and limited like every
 * player name. The lobby's own cleaning leaves such a name unchanged. A name needs one visible character; zero-width
 * spaces and joiners alone count as no name, while joiners inside an emoji stay.
 */
internal fun profileName(value: String): String {
    val clean = limitPlayerName(value.filterNot(Char::isISOControl).trim()).trimEnd()
    return if (clean.any { !it.isWhitespace() && it.category != CharCategory.FORMAT }) clean else ""
}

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
        PlayerProfile(
            name = profileName(preferences.getString(nameKey(0), "").orEmpty()),
            symbol = PlayerSymbol.fromSaved(preferences.getString(SYMBOL_KEY, null)),
        )

    /**
     * Calls [onChange] whenever saved players change, also when another window of the app saves the profile, until the
     * returned function runs.
     */
    fun observe(onChange: () -> Unit): () -> Unit {
        // Preferences hold listeners weakly; the returned function keeps this one alive while it is observed.
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, _ -> onChange() }
        preferences.registerOnSharedPreferenceChangeListener(listener)
        profileState.registerOnSharedPreferenceChangeListener(listener)
        return {
            preferences.unregisterOnSharedPreferenceChangeListener(listener)
            profileState.unregisterOnSharedPreferenceChangeListener(listener)
        }
    }

    /** Installs from before the first-start page see it once, filled in with the name and symbol they already had. */
    fun isProfileConfirmed(): Boolean = profileState.getBoolean(CONFIRMED_KEY, false)

    fun saveProfile(profile: PlayerProfile) {
        val name = profileName(profile.name)
        require(name.isNotEmpty())
        preferences.edit {
            putString(nameKey(0), name)
            putString(SYMBOL_KEY, profile.symbol.name)
        }
        profileState.edit { putBoolean(CONFIRMED_KEY, true) }
    }

    private fun savedName(index: Int) = clean(preferences.getString(nameKey(index), "").orEmpty())

    private fun clean(name: String) = limitPlayerName(name.trim()).trimEnd()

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
