/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess

import androidx.test.ext.junit.runners.AndroidJUnit4
import de.koehlerspeyer.games.kritzelguess.game.LabelComparator
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class LabelComparatorAndroidTest {
    @Test
    fun collatorIgnoresPresentation() {
        listOf("Sunglasses", "sun glasses", "SUN_GLASSES", "Sün-Glässes").forEach {
            assertTrue(LabelComparator.equivalent(first = "Sun-Glasses", second = it))
        }
        assertTrue(LabelComparator.equivalent(first = "STRASSE", second = "Straße"))
        assertTrue(LabelComparator.equivalent(first = "coeur", second = "cœur"))
        assertFalse(LabelComparator.equivalent(first = "sunglasses", second = "sun"))
    }
}
