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

internal class PlayTogetherAccessRule(private val areRulesAccepted: Boolean = true) : ExternalResource() {
    override fun before() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        context.getSharedPreferences(PlayTogetherAccessRepository.PREFERENCES, 0).edit(commit = true) { clear() }
        if (areRulesAccepted) PlayTogetherAccessRepository(context).acceptRules()
    }
}
