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
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import androidx.test.espresso.Espresso.pressBack
import androidx.test.platform.app.InstrumentationRegistry
import de.koehlerspeyer.games.kritzelguess.R
import de.koehlerspeyer.games.kritzelguess.game.GameState
import de.koehlerspeyer.games.kritzelguess.tapDialogButton
import de.koehlerspeyer.games.kritzelguess.tapPageBack
import de.koehlerspeyer.games.kritzelguess.ui.campaign.farmProgress
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

/** Home's first page: the picture journey, then playing together on several devices, then the quick game. */
class HomeDoorsTest {
    @get:Rule val compose = createComposeRule()

    private val pressed = mutableListOf<String>()
    private var state by mutableStateOf(GameState(isLoading = false))
    private var journey by mutableStateOf(HomeJourney(onOpen = { pressed += "journey" }))

    private fun show() = compose.setContent {
        HomeStage(
            state = state,
            actions =
                HomeActions(
                    onQuickGame = { pressed += it.name },
                    onHelp = { pressed += "help" },
                    onAbout = {},
                    onHighScores = { pressed += "scores" },
                    onTogether = { pressed += "together" },
                    journey = journey,
                ),
        )
    }

    private fun label(id: Int) = InstrumentationRegistry.getInstrumentation().targetContext.getString(id)

    private fun bounds(tag: String) = compose.onNodeWithTag(tag).getBoundsInRoot()

    private fun tap(tag: String) = compose.tapDialogButton(hasTestTag(tag))

    @Test
    fun threeDoorsLeadToTheGames() {
        show()
        val doors = listOf("play", "play_together", "quick_game")
        assertEquals(doors, doors.sortedBy { bounds(it).top })
        compose.onNodeWithTag("play").assertTextEquals(label(R.string.play))
        // The game across several devices is the app's specialty, so its door is bigger than the quick game's.
        assertTrue(bounds("play_together").height > bounds("quick_game").height)
        // The options sit in the corner, however short the name beside them is.
        val page = compose.onRoot().getBoundsInRoot()
        assertTrue("The options are in the corner", page.right - bounds("options_button").right < CORNER)
        tap("play")
        tap("play_together")
        assertEquals(listOf("journey", "together"), pressed)
    }

    @Test
    fun optionsLeadToResetAndAbout() {
        show()
        compose.onNodeWithTag("options_button").performClick()
        compose.onNodeWithTag("game_reset").assertExists()
        compose.onNodeWithTag("about").assertExists()
    }

    @Test
    fun theJourneyShowsItsPicture() {
        journey = HomeJourney(onOpen = { pressed += "journey" }, progress = farmProgress(finished = 4))
        show()
        // The drawings are only decoration here. The door still says no more than Play.
        compose.onNodeWithTag("play").assertTextEquals(label(R.string.play)).assertIsEnabled()
        tap("play")
        assertEquals(listOf("journey"), pressed)
    }

    @Test
    fun quickGamesSitBehindTheirDoor() {
        show()
        tap("quick_game")
        QuickGame.entries.forEach { tap(it.tag) }
        tap("high_scores")
        compose.onNodeWithTag("how_to_play").performClick()
        assertEquals(QuickGame.entries.map { it.name } + listOf("scores", "help"), pressed)
        compose.tapPageBack()
        compose.onNodeWithTag("quick_game").assertIsDisplayed()
        // The system's Back does the same.
        compose.onNodeWithTag("options_button").performClick()
        compose.onNodeWithTag("music_toggle").assertExists()
        pressBack()
        compose.onNodeWithTag("options_button").assertIsDisplayed()
    }

    @Test
    fun gamesWaitForTheModel() {
        state = GameState(isLoading = true)
        show()
        compose.onNodeWithTag("play").assertIsNotEnabled()
        compose.onNodeWithTag("play_together").assertIsEnabled()
        tap("quick_game")
        QuickGame.entries.forEach { compose.onNodeWithTag(it.tag).assertIsNotEnabled() }
        compose.runOnIdle { state = GameState(isLoading = false, error = "No model") }
        compose.onNodeWithTag(QuickGame.POINTS.tag).assertIsNotEnabled()
        compose.tapPageBack()
        // Without a model, the journey still shows the pictures that are already there.
        compose.onNodeWithTag("play").assertIsEnabled()
        compose.runOnIdle { state = GameState(isLoading = false) }
        tap("quick_game")
        compose.onNodeWithTag(QuickGame.POINTS.tag).assertIsEnabled()
    }

    private companion object {
        val CORNER = 40.dp
    }
}
