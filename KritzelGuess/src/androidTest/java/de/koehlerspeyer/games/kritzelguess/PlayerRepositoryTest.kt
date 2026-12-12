/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess

import androidx.core.content.edit
import androidx.test.platform.app.InstrumentationRegistry
import de.koehlerspeyer.games.kritzelguess.data.PlayerProfile
import de.koehlerspeyer.games.kritzelguess.data.PlayerRepository
import de.koehlerspeyer.games.kritzelguess.game.PlayerSetup
import de.koehlerspeyer.games.kritzelguess.game.lineup
import de.koehlerspeyer.games.kritzelguess.multiplayer.PlayerSymbol
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class PlayerRepositoryTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val players = context.getSharedPreferences(PlayerRepository.PREFERENCES_NAME, 0)
    private val profileState = context.getSharedPreferences(PlayerRepository.PROFILE_PREFERENCES_NAME, 0)

    @Before
    fun clear() {
        players.edit(commit = true) { clear() }
        profileState.edit(commit = true) { clear() }
    }

    @After
    fun restore() {
        clear()
        KritzelGuessTestRunner.confirmProfile(context)
    }

    @Test
    fun guestsKeepPlayerOne() {
        val repository = PlayerRepository(context)
        repository.saveProfile(PlayerProfile("Mia", PlayerSymbol.PRETZEL))
        assertEquals(PlayerSetup(), repository.load())
        val guests = listOf("Ben", "Cleo", "Dan")
        repository.save(PlayerSetup(4, guests))
        assertEquals(PlayerSetup(4, guests), PlayerRepository(context).load())
        // Fewer players keep the other saved guest names for next time.
        repository.save(PlayerSetup(2, guests))
        assertEquals(PlayerSetup(2, guests), PlayerRepository(context).load())
        assertEquals(listOf("Mia", "Ben"), PlayerRepository(context).load().lineup("Mia"))
        assertEquals(PlayerProfile("Mia", PlayerSymbol.PRETZEL), PlayerRepository(context).profile())
    }

    @Test
    fun confirmedOnceSaved() {
        val repository = PlayerRepository(context)
        assertFalse(repository.isProfileConfirmed())
        assertEquals(PlayerProfile("", PlayerSymbol.HAT), repository.profile())
        assertThrows(IllegalArgumentException::class.java) {
            repository.saveProfile(PlayerProfile(" ", PlayerSymbol.STAG))
        }
        assertFalse(repository.isProfileConfirmed())
        repository.saveProfile(PlayerProfile("  abcdefghijklmnopqrst ", PlayerSymbol.STAG))
        assertTrue(PlayerRepository(context).isProfileConfirmed())
        assertEquals(PlayerProfile("abcdefghijklmnop", PlayerSymbol.STAG), PlayerRepository(context).profile())
    }

    @Test
    fun legacyNameBecomesProfile() {
        // Before profiles, Player 1's name came from the setup dialog and the symbol only from nearby games.
        players.edit(commit = true) {
            putString("name_0", "Ada")
            putString("nearby_symbol", "MUG")
        }
        val repository = PlayerRepository(context)
        assertFalse(repository.isProfileConfirmed())
        assertEquals(PlayerProfile("Ada", PlayerSymbol.CHOCOLATE), repository.profile())
    }
}
