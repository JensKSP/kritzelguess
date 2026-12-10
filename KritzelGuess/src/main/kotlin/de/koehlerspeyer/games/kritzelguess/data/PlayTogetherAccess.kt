/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.data

import android.content.Context
import androidx.core.content.edit

/** Outcome of the neutral manual age check. The entered age itself is never stored. */
internal enum class PlayTogetherAccess {
    UNCHECKED,
    ALLOWED,
    UNAVAILABLE,
}

/** App minimum age for Nearby and sharing. The manual age question does not advertise an unlocking answer. */
internal const val PLAY_TOGETHER_MINIMUM_AGE = 16

internal class PlayTogetherAccessRepository(context: Context) {
    private val preferences = context.applicationContext.getSharedPreferences(PREFERENCES, 0)

    fun load(): PlayTogetherAccess =
        when (preferences.getString(KEY_ACCESS, null)) {
            VALUE_ALLOWED -> PlayTogetherAccess.ALLOWED
            VALUE_UNAVAILABLE -> PlayTogetherAccess.UNAVAILABLE
            else -> PlayTogetherAccess.UNCHECKED
        }

    /** Keeps only the outcome, so a different answer later cannot unlock the features again. */
    fun saveAgeCheck(isAllowed: Boolean) {
        preferences.edit(commit = true) { putString(KEY_ACCESS, if (isAllowed) VALUE_ALLOWED else VALUE_UNAVAILABLE) }
    }

    fun isGoogleBlocked(): Boolean = preferences.getBoolean(KEY_GOOGLE_BLOCKED, false)

    fun saveGoogleBlock(isBlocked: Boolean) {
        preferences.edit(commit = true) { putBoolean(KEY_GOOGLE_BLOCKED, isBlocked) }
    }

    fun isRulesAccepted(): Boolean = preferences.getInt(KEY_RULES, 0) >= RULES_VERSION

    fun acceptRules() {
        preferences.edit(commit = true) { putInt(KEY_RULES, RULES_VERSION) }
    }

    companion object {
        const val PREFERENCES = "play_together"
        private const val KEY_ACCESS = "age_check"
        private const val KEY_RULES = "rules_version"
        private const val KEY_GOOGLE_BLOCKED = "google_blocked"
        private const val VALUE_ALLOWED = "allowed"
        private const val VALUE_UNAVAILABLE = "unavailable"

        // Existing acceptance stays valid across wording updates; never ask again for a new round or app launch.
        private const val RULES_VERSION = 1
    }
}
