/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.data

import android.content.Context
import androidx.core.content.edit
import java.time.LocalDate
import java.time.Period

/** Outcome of the one-time neutral age check. The date of birth itself is never stored. */
internal enum class PlayTogetherAccess {
    UNCHECKED,
    ALLOWED,
    UNAVAILABLE,
}

/**
 * Play together runs Google Nearby and Bluetooth, and sharing sends drawings to other apps. Google Play's Families
 * policy keeps such SDKs and social features away from children, so both stay behind this age. Never show it in the age
 * check itself: a neutral age screen must not tell players which answer unlocks a feature.
 */
internal const val PLAY_TOGETHER_MINIMUM_AGE = 16

internal fun isPlayTogetherAge(birth: LocalDate, today: LocalDate): Boolean =
    !birth.isAfter(today) && Period.between(birth, today).years >= PLAY_TOGETHER_MINIMUM_AGE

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

    fun isRulesAccepted(): Boolean = preferences.getInt(KEY_RULES, 0) >= RULES_VERSION

    fun acceptRules() {
        preferences.edit(commit = true) { putInt(KEY_RULES, RULES_VERSION) }
    }

    companion object {
        const val PREFERENCES = "play_together"
        private const val KEY_ACCESS = "age_check"
        private const val KEY_RULES = "rules_version"
        private const val VALUE_ALLOWED = "allowed"
        private const val VALUE_UNAVAILABLE = "unavailable"

        // Raise when the Play together rules change, so every player accepts the new rules once.
        private const val RULES_VERSION = 1
    }
}
