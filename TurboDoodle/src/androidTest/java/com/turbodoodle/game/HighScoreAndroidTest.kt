/*
 * Copyright (c) 2026 Jens Köhler <jens+turbodoodle@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package com.turbodoodle.game

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.turbodoodle.game.data.HighScoreRepository
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class HighScoreAndroidTest {

    @Test
    fun submittedScorePersistsAcrossRepositoryInstances() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val preferences = context.getSharedPreferences("high_scores", 0)
        preferences.edit().clear().commit()
        try {
            HighScoreRepository(context).submit("Jens", 9999, "Random · 3 rounds")
            assertEquals("Jens", HighScoreRepository(context).load().first().name)
            assertEquals(9999, HighScoreRepository(context).load().first().score)
        } finally {
            preferences.edit().clear().commit()
        }
    }
}
