/*
 * Copyright (c) 2026 Jens Köhler <jens+turbodoodle@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package com.turbodoodle.game

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.turbodoodle.game.game.LabelComparator
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class LabelComparatorAndroidTest {
    @Test
    fun androidCollatorForgivesPresentationDifferencesOnly() {
        listOf("Sunglasses", "sun glasses", "SUN_GLASSES", "Sün-Glässes").forEach {
            assertTrue(LabelComparator.equivalent("Sun-Glasses", it))
        }
        assertTrue(LabelComparator.equivalent("STRASSE", "Straße"))
        assertTrue(LabelComparator.equivalent("coeur", "cœur"))
        assertFalse(LabelComparator.equivalent("sunglasses", "sun"))
    }
}
