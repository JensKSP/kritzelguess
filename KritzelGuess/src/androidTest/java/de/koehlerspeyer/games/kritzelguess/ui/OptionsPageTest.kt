/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.platform.app.InstrumentationRegistry
import de.koehlerspeyer.games.kritzelguess.R
import de.koehlerspeyer.games.kritzelguess.game.GameState
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

/** The options, with the way to start the whole game over. */
class OptionsPageTest {
    @get:Rule val compose = createComposeRule()

    private var isMusicEnabled by mutableStateOf(false)
    private var resets = 0
    private var abouts = 0

    private fun show() = compose.setContent {
        HomeStage(
            state = GameState(isLoading = false),
            actions =
                HomeActions(
                    onQuickGame = {},
                    onHelp = {},
                    onAbout = { abouts++ },
                    onHighScores = {},
                    onReset = { resets++ },
                ),
            preferences =
                homePreferences().copy(isMusicEnabled = isMusicEnabled, onMusicEnabled = { isMusicEnabled = it }),
            firstPage = HomePage.OPTIONS,
        )
    }

    private fun text(id: Int) = InstrumentationRegistry.getInstrumentation().targetContext.getString(id)

    @Test
    fun resettingAsksFirst() {
        show()
        val row = compose.onNodeWithTag("game_reset")
        row.performScrollTo().performClick()
        listOf(R.string.game_reset_deleted, R.string.game_reset_after).forEach {
            compose.onNodeWithText(text(it)).assertIsDisplayed()
        }
        compose.onNodeWithTag("game_reset_cancel").performClick()
        compose.onNodeWithTag("game_reset_confirm").assertDoesNotExist()
        assertEquals(0, resets)
        row.performClick()
        compose.onNodeWithTag("game_reset_confirm").performClick()
        compose.onNodeWithTag("game_reset_confirm").assertDoesNotExist()
        assertEquals(1, resets)
    }

    @Test
    fun theWholeRowSwitches() {
        show()
        compose.onNodeWithTag("music_toggle").assertIsOff().performClick().assertIsOn()
        compose.onNodeWithText(text(R.string.music)).performClick()
        compose.onNodeWithTag("music_toggle").assertIsOff()
        compose.onNodeWithTag("about").performScrollTo().performClick()
        assertEquals(1, abouts)
    }
}
