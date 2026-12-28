/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.data

import android.app.Activity
import android.app.LocaleManager
import android.content.Context
import android.content.res.Configuration
import android.os.Build
import android.os.LocaleList
import androidx.core.content.edit

/** Framework app locales on Android 13+, with a persisted context override on Android 12. */
internal object AppLanguage {
    private const val PREFERENCES = "language"
    private const val LOCALE_TAG = "locale_tag"

    fun selected(context: Context): String =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            context.getSystemService(LocaleManager::class.java).applicationLocales.toLanguageTags()
        } else {
            context.getSharedPreferences(PREFERENCES, 0).getString(LOCALE_TAG, "").orEmpty()
        }

    fun select(activity: Activity, tag: String) {
        if (selected(activity) == tag) return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            activity.getSystemService(LocaleManager::class.java).applicationLocales = LocaleList.forLanguageTags(tag)
        } else {
            activity.getSharedPreferences(PREFERENCES, 0).edit(commit = true) { putString(LOCALE_TAG, tag) }
            activity.recreate()
        }
    }

    /** Forgets the framework's choice. Android 12 keeps it in the app's own preferences. */
    fun followDevice(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            context.getSystemService(LocaleManager::class.java).applicationLocales = LocaleList.getEmptyLocaleList()
        }
    }

    fun localizedContext(base: Context): Context {
        val tag = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) "" else selected(base)
        return if (tag.isEmpty()) {
            base
        } else {
            val configuration = Configuration(base.resources.configuration)
            configuration.setLocales(LocaleList.forLanguageTags(tag))
            base.createConfigurationContext(configuration)
        }
    }
}
