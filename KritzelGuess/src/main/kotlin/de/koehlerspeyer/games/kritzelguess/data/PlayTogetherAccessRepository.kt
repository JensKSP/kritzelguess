/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.data

import android.content.Context
import androidx.core.content.edit

internal class PlayTogetherAccessRepository(context: Context) {
    private val preferences = context.applicationContext.getSharedPreferences(PREFERENCES, 0)

    init {
        // Erase retired local gate data on upgrade; keep Google restrictions and accepted rules.
        context.applicationContext.deleteSharedPreferences("parent_controls")
        if (preferences.contains("age_check")) preferences.edit(commit = true) { remove("age_check") }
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
        private const val KEY_RULES = "rules_version"
        private const val KEY_GOOGLE_BLOCKED = "google_blocked"

        // Existing acceptance stays valid across wording updates; never ask again for a new round or app launch.
        private const val RULES_VERSION = 1

        /** For a new start of the game. Google's restriction stays, so a reset is no way around it. */
        fun forgetRules(context: Context) {
            context.getSharedPreferences(PREFERENCES, 0).edit(commit = true) { remove(KEY_RULES) }
        }
    }
}
