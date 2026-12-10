/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess

import androidx.core.content.edit
import androidx.test.platform.app.InstrumentationRegistry
import de.koehlerspeyer.games.kritzelguess.data.PlayTogetherAccessRepository
import org.junit.rules.ExternalResource

/**
 * Sets the one-time age check and Play together rules before the Activity launches. [isAllowed] null starts from a
 * device that has not answered yet; true lets device flows tap Play together without the gate dialogs.
 */
internal class PlayTogetherAccessRule(private val isAllowed: Boolean?) : ExternalResource() {
    override fun before() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        context.getSharedPreferences(PlayTogetherAccessRepository.PREFERENCES, 0).edit(commit = true) { clear() }
        val repository = PlayTogetherAccessRepository(context)
        repository.saveAgeCheck(isAllowed = isAllowed ?: return)
        if (isAllowed) repository.acceptRules()
    }
}
