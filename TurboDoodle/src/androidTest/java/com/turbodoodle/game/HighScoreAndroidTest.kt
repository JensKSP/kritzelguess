/*
 * Copyright (c) 2026 Jens Köhler <jens+turbodoodle@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package com.turbodoodle.game

import androidx.activity.compose.setContent
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.turbodoodle.game.data.HighScoreRepository
import com.turbodoodle.game.ui.HighScoreNameDialog
import com.turbodoodle.game.ui.theme.TurboDoodleTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class HighScoreAndroidTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()

    @Test
    fun nameEntryCapsAtSixteenCharactersAndSubmits() {
        var submitted = ""
        compose.activity.setContent {
            TurboDoodleTheme {
                HighScoreNameDialog(1234, onSubmit = { submitted = it }, onSkip = {})
            }
        }
        compose.onNodeWithTag("high_score_name").performTextInput("abcdefghijklmnopqrst")
        compose.onNodeWithTag("save_high_score").performClick()
        compose.runOnIdle { assertEquals("abcdefghijklmnop", submitted) }
    }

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
