/*
 * Copyright (c) 2026 Jens Köhler <jens+turbodoodle@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package com.turbodoodle.game

import androidx.test.platform.app.InstrumentationRegistry
import com.turbodoodle.game.data.PlayerRepository
import com.turbodoodle.game.game.PlayerSetup
import org.junit.Assert.*
import org.junit.Test

class PlayerRepositoryTest {
    @Test
    fun savesCountAndAllNamesAcrossRepositoryInstances() {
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
