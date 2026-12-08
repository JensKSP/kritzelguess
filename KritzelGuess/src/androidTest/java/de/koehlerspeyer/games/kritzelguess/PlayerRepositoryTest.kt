/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess

import androidx.test.platform.app.InstrumentationRegistry
import de.koehlerspeyer.games.kritzelguess.data.PlayerRepository
import de.koehlerspeyer.games.kritzelguess.game.PlayerSetup
import de.koehlerspeyer.games.kritzelguess.multiplayer.NearbyMultiplayerSession
import org.junit.Assert.assertEquals
import org.junit.Test

class PlayerRepositoryTest {
    @Test
    fun playerSetupPersists() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val preferences = context.getSharedPreferences("players", 0)
        preferences.edit().clear().commit()
        try {
            assertEquals(PlayerSetup(), PlayerRepository(context).load())
            val names = listOf("Ada", "Ben", "Cleo", "Dan")
            PlayerRepository(context).save(PlayerSetup(4, names))
            assertEquals(PlayerSetup(4, names), PlayerRepository(context).load())
            PlayerRepository(context).save(PlayerSetup(1, names))
            assertEquals(PlayerSetup(1, names), PlayerRepository(context).load())
        } finally {
            preferences.edit().clear().commit()
        }
    }

    @Test
    fun nearbyNameIsPlayerOne() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val context = instrumentation.targetContext
        val preferences = context.getSharedPreferences("players", 0)
        preferences.edit().clear().commit()
        try {
            PlayerRepository(context).save(PlayerSetup(2, listOf("Ada", "Ben", "", "")))
            val session = NearbyMultiplayerSession.get(context)
            instrumentation.runOnMainSync { session.setNickname("  Mia ") }
            assertEquals(listOf("Mia", "Ben", "", ""), PlayerRepository(context).load().names)
            assertEquals("Mia", session.state.value.nickname)
            // A blank name never replaces the saved one.
            PlayerRepository(context).saveFirstName(" ")
            assertEquals("Mia", PlayerRepository(context).firstName())
        } finally {
            preferences.edit().clear().commit()
        }
    }
}
