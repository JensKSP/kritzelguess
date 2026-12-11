/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.data

import androidx.test.platform.app.InstrumentationRegistry
import java.time.LocalDate
import java.util.concurrent.atomic.AtomicLong
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class ParentControlsRepositoryTest {
    private val context
        get() = InstrumentationRegistry.getInstrumentation().targetContext

    private val preferences
        get() = context.getSharedPreferences(ParentControlsRepository.PREFERENCES, 0)

    @Before
    fun reset() {
        preferences.edit().clear().commit()
    }

    @After
    fun cleanup() {
        preferences.edit().clear().commit()
    }

    @Test
    fun permissionRequiresExplicitSave() = runBlocking {
        val repository = ParentControlsRepository(context)
        assertFalse(repository.read().isNearbyEnabled)
        assertTrue(repository.createPin(birthdate = LocalDate.of(1970, 1, 1), pin = "732946"))
        assertFalse(repository.read().isNearbyEnabled)
        assertFalse(repository.read().isSharingEnabled)
        assertTrue(repository.save(pin = "732946", isNearbyEnabled = true, isSharingEnabled = false))
        assertTrue(ParentControlsRepository(context).read().isNearbyEnabled)
        assertFalse(ParentControlsRepository(context).read().isSharingEnabled)
        assertTrue(repository.save(pin = "732946", isNearbyEnabled = false, isSharingEnabled = false))
        assertFalse(repository.read().isNearbyEnabled)
    }

    @Test
    fun underageSetupCreatesNothing() = runBlocking {
        val repository = ParentControlsRepository(context)
        assertFalse(repository.createPin(birthdate = LocalDate.now().minusYears(10), pin = "732946"))
        assertFalse(repository.read().hasParentPin)
        assertTrue(preferences.all.isEmpty())
    }

    @Test
    fun wrongPinCannotEnableSharing() = runBlocking {
        val repository = ParentControlsRepository(context)
        assertTrue(repository.createPin(birthdate = LocalDate.of(1970, 1, 1), pin = "732946"))
        assertFalse(repository.createPin(birthdate = LocalDate.of(1980, 1, 1), pin = "123456"))
        assertFalse(repository.save(pin = "123456", isNearbyEnabled = true, isSharingEnabled = true))
        assertFalse(repository.read().isNearbyEnabled)
        assertFalse(repository.read().isSharingEnabled)
        assertTrue(repository.unlock("732946"))
    }

    @Test
    fun attemptsStayLockedAcrossReload() = runBlocking {
        val now = AtomicLong(1000)
        val repository = ParentControlsRepository(context, now::get)
        assertTrue(repository.createPin(birthdate = LocalDate.of(1970, 1, 1), pin = "732946"))
        repeat(5) { assertFalse(repository.unlock("000000")) }
        assertFalse(ParentControlsRepository(context, now::get).unlock("732946"))
        now.addAndGet(31_000)
        assertTrue(ParentControlsRepository(context, now::get).unlock("732946"))
    }

    @Test
    fun rawCredentialsAreNotStored() = runBlocking {
        val repository = ParentControlsRepository(context)
        assertTrue(repository.createPin(birthdate = LocalDate.of(1970, 1, 1), pin = "732946"))
        assertEquals(setOf("pin_v1", "nearby_allowed", "sharing_allowed"), preferences.all.keys)
        assertFalse(preferences.all.values.any { (it as? String)?.contains("732946") == true })
        assertFalse(preferences.all.keys.any { it.contains("birth") || it.contains("age") })
    }
}
