/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess

import android.app.LocaleManager
import android.os.Build
import android.os.LocaleList
import androidx.core.content.edit
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.rules.ExternalResource

/** Select English before launch, with a localized override only in the isolated media package. */
internal class LocalE2eLocaleRule : ExternalResource() {
    override fun before() {
        val args = InstrumentationRegistry.getArguments()
        if (!args.containsKey("role")) return
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        check(context.packageName.endsWith(".qa"))
        val language = args.getString("mediaLanguage") ?: "en"
        require(language == "en" || language == "de" && context.packageName.endsWith(".media.qa"))
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            context.getSystemService(LocaleManager::class.java).applicationLocales =
                LocaleList.forLanguageTags(language)
        } else {
            context.getSharedPreferences("language", 0).edit(commit = true) { putString("locale_tag", language) }
        }
    }
}
