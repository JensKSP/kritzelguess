/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess

import androidx.test.platform.app.InstrumentationRegistry
import de.koehlerspeyer.games.kritzelguess.data.PlayerRepository
import de.koehlerspeyer.games.kritzelguess.game.PlayerSetup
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
}
