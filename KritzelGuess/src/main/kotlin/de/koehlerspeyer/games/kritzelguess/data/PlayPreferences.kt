/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.data

import android.content.Context
import androidx.core.content.edit
import de.koehlerspeyer.games.kritzelguess.game.DEFAULT_TIME_PERCENT
import de.koehlerspeyer.games.kritzelguess.game.DRAWING_TIME_PERCENT
import de.koehlerspeyer.games.kritzelguess.game.GameFormat
import de.koehlerspeyer.games.kritzelguess.game.GameMode
import de.koehlerspeyer.games.kritzelguess.game.PlayDefaults
import de.koehlerspeyer.games.kritzelguess.game.multiplayer.MultiplayerLimits
import de.koehlerspeyer.games.kritzelguess.game.multiplayer.MultiplayerSettings

private const val TIME_PERCENT = "drawing_time_percent"
private const val FORMAT = "game_format"
private const val ROUNDS = "lobby_rounds"

internal class PlayPreferences(context: Context) {
    private val preferences = context.getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE)

    var timePercent: Int
        get() =
            preferences.getInt(TIME_PERCENT, DEFAULT_TIME_PERCENT).takeIf { it in DRAWING_TIME_PERCENT }
                ?: DEFAULT_TIME_PERCENT
        set(value) = preferences.edit { putInt(TIME_PERCENT, value) }

    var format: GameFormat
        get() =
            GameFormat.entries.find { it.name == preferences.getString(FORMAT, null) } ?: GameFormat.POINTS_CHALLENGE
        set(value) = preferences.edit { putString(FORMAT, value.name) }

    fun savedMode(format: GameFormat): GameMode? {
        val saved = preferences.getString("mode_$format", null)
        return GameMode.entries.find {
            it.name == saved && (format != GameFormat.ALL_YOU_CAN_DRAW || it.fixedModel != null)
        }
    }

    fun saveMode(format: GameFormat, mode: GameMode) {
        preferences.edit { putString("mode_$format", mode.name) }
    }

    fun lobbySettings(): MultiplayerSettings {
        val defaults = load()
        val rounds = preferences.getInt(ROUNDS, MultiplayerSettings().rounds)
        return MultiplayerSettings(
            format = defaults.format,
            mode = defaults.modes.getValue(defaults.format),
            timePercent = defaults.timePercent,
            rounds = rounds.coerceIn(minimumValue = 1, maximumValue = MultiplayerLimits.MAX_ROUNDS),
        )
    }

    fun saveLobby(settings: MultiplayerSettings) {
        preferences.edit {
            putString(FORMAT, settings.format.name)
            putString("mode_${settings.format}", settings.mode.name)
            putInt(TIME_PERCENT, settings.timePercent)
            putInt(ROUNDS, settings.rounds)
        }
    }

    fun load(): PlayDefaults {
        val modes =
            GameFormat.entries.associateWith { format ->
                savedMode(format) ?: if (format == GameFormat.ALL_YOU_CAN_DRAW) GameMode.EASY else GameMode.INCREASING
            }
        return PlayDefaults(format, modes, timePercent)
    }

    companion object {
        const val PREFERENCES_NAME = "play_settings"
    }
}
