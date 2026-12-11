/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.data

import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PlayTogetherAccessRepositoryTest {
    @Test
    fun upgradeErasesLocalGateData() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val retired = context.getSharedPreferences("parent_controls", 0)
        retired.edit().putString("pin_v1", "retired-hash").putBoolean("nearby_allowed", false).commit()
        val current = context.getSharedPreferences(PlayTogetherAccessRepository.PREFERENCES, 0)
        current
            .edit()
            .clear()
            .putString("age_check", "allowed")
            .putBoolean("google_blocked", true)
            .putInt("rules_version", 1)
            .commit()
        try {
            val repository = PlayTogetherAccessRepository(context)
            assertTrue(repository.isGoogleBlocked())
            assertTrue(repository.isRulesAccepted())
            repository.saveGoogleBlock(isBlocked = true)
            repository.acceptRules()
            val reloaded = PlayTogetherAccessRepository(context)
            assertTrue(context.getSharedPreferences("parent_controls", 0).all.isEmpty())
            assertFalse(current.contains("age_check"))
            assertTrue(reloaded.isGoogleBlocked())
            assertTrue(reloaded.isRulesAccepted())
        } finally {
            current.edit().clear().commit()
            context.deleteSharedPreferences("parent_controls")
        }
    }
}
