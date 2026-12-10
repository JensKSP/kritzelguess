/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess

import androidx.core.content.edit
import androidx.test.platform.app.InstrumentationRegistry
import de.koehlerspeyer.games.kritzelguess.data.ParentControlsRepository
import de.koehlerspeyer.games.kritzelguess.data.PlayTogetherAccessRepository
import java.time.LocalDate
import kotlinx.coroutines.runBlocking
import org.junit.rules.ExternalResource

/** Explicit adult-approved test fixtures; production never infers parental permission from a player's age. */
internal class PlayTogetherAccessRule(
    private val isAllowed: Boolean?,
    private val areRulesAccepted: Boolean = true,
) : ExternalResource() {
    override fun before() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        context.getSharedPreferences(PlayTogetherAccessRepository.PREFERENCES, 0).edit(commit = true) { clear() }
        context.getSharedPreferences(ParentControlsRepository.PREFERENCES, 0).edit(commit = true) { clear() }
        if (isAllowed != null) {
            runBlocking {
                val parents = ParentControlsRepository(context)
                check(parents.createPin(birthdate = LocalDate.of(1970, 1, 1), pin = "732946"))
                check(parents.save(pin = "732946", isNearbyEnabled = isAllowed, isSharingEnabled = isAllowed))
            }
        }
        if (areRulesAccepted && isAllowed == true) PlayTogetherAccessRepository(context).acceptRules()
    }
}
