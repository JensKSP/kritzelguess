/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.data

import android.content.Context
import androidx.core.content.edit
import de.koehlerspeyer.games.kritzelguess.game.MAX_PLAYERS
import de.koehlerspeyer.games.kritzelguess.game.MAX_PLAYER_NAME_LENGTH
import de.koehlerspeyer.games.kritzelguess.game.PlayerSetup

internal class PlayerRepository(context: Context) {
    private val preferences = context.applicationContext.getSharedPreferences("players", 0)

    fun load() =
        PlayerSetup(
            count = preferences.getInt("count", 1).coerceIn(minimumValue = 1, maximumValue = MAX_PLAYERS),
            names =
                List(MAX_PLAYERS) { index ->
                    preferences.getString("name_$index", "").orEmpty().trim().take(MAX_PLAYER_NAME_LENGTH)
                },
        )

    /** Player 1 is also this device's name in nearby games, so both screens show and edit the same name. */
    fun firstName(): String = load().names.first()

    fun saveFirstName(name: String) {
        val clean = name.trim().take(MAX_PLAYER_NAME_LENGTH)
        if (clean.isNotBlank()) preferences.edit { putString("name_0", clean) }
    }

    /** The symbol this device's player chose for nearby games, by name; the lobby code checks it. */
    fun nearbySymbol(): String? = preferences.getString("nearby_symbol", null)

    fun saveNearbySymbol(name: String) {
        preferences.edit { putString("nearby_symbol", name) }
    }

    fun save(setup: PlayerSetup) {
        require(setup.activeNames.all { it.isNotBlank() })
        preferences.edit {
            putInt("count", setup.count)
            setup.names.forEachIndexed { index, name ->
                putString("name_$index", name.trim().take(MAX_PLAYER_NAME_LENGTH))
            }
        }
    }
}
