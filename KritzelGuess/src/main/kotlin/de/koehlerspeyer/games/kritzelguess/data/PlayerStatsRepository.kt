/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.data

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import de.koehlerspeyer.games.kritzelguess.game.PlayerStats
import de.koehlerspeyer.games.kritzelguess.game.PlayerStatsStore

/** Player 1's statistics and badges in the app's private preferences; backup excludes them like all app data. */
internal class PlayerStatsRepository(context: Context) : PlayerStatsStore {
    private val preferences = context.applicationContext.getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE)

    override fun load(): PlayerStats = PlayerStatsCodec.decode(preferences.getString(STATS_KEY, null).orEmpty())

    override fun save(stats: PlayerStats) {
        preferences.edit { putString(STATS_KEY, PlayerStatsCodec.encode(stats)) }
    }

    /** Calls [onChange] after each saved change of the statistics, not of the match progress beside them. */
    fun observe(onChange: () -> Unit): () -> Unit {
        // Preferences hold listeners weakly; the returned function keeps this one alive while it is observed. A null
        // key means the file was cleared.
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
            if (key == null || key == STATS_KEY) onChange()
        }
        preferences.registerOnSharedPreferenceChangeListener(listener)
        return { preferences.unregisterOnSharedPreferenceChangeListener(listener) }
    }

    companion object {
        const val PREFERENCES_NAME = "player_stats"
        private const val STATS_KEY = "stats"
    }
}
