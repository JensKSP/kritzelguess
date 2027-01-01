/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui.campaign

import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.test.espresso.Espresso.pressBack
import de.koehlerspeyer.games.kritzelguess.R
import de.koehlerspeyer.games.kritzelguess.game.RoundOutcome
import de.koehlerspeyer.games.kritzelguess.game.campaign.CampaignAttempt
import de.koehlerspeyer.games.kritzelguess.game.campaign.MAX_STARS
import de.koehlerspeyer.games.kritzelguess.game.campaign.UnfinishedDrawing
import de.koehlerspeyer.games.kritzelguess.game.campaign.atLevel
import de.koehlerspeyer.games.kritzelguess.game.campaign.stars
import de.koehlerspeyer.games.kritzelguess.ml.DrawingDifficulty
import de.koehlerspeyer.games.kritzelguess.tapDialogButton
import de.koehlerspeyer.games.kritzelguess.ui.JourneySounds
import de.koehlerspeyer.games.kritzelguess.ui.LocalJourneySounds
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test

/** The player chooses between three drawings, and all but the easy one have a clock. */
class CampaignLevelsUiTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    private val journey = FakeJourney()
    private var look by mutableStateOf(StageLook())
    private val bed = farm.places.first()
    private var onAnnounce by mutableStateOf<(RoundOutcome?) -> Unit>({})

    @Before
    fun show() {
        choose(DrawingDifficulty.MEDIUM)
        compose.setContent {
            CompositionLocalProvider(LocalJourneySounds provides JourneySounds(announce = onAnnounce)) {
                JourneyMusicEffect(journey.state)
                JourneyStage(journey, look)
            }
        }
    }

    @Test
    fun cardOffersThreeDrawings() {
        val tiles = DrawingDifficulty.entries.map { "journey_level_${it.stars}" to it }
        val names = listOf("Carrot", "Pumpkin", "Rabbit")
        tiles.zip(names).forEach { (tile, name) ->
            val (tag, level) = tile
            val stars = look.text(R.string.campaign_stars, level.stars, MAX_STARS)
            val node = compose.onNodeWithTag(tag).assertIsDisplayed()
            listOf(name, stars).forEach { node.assert(hasContentDescription(it, substring = true)) }
            if (level == DrawingDifficulty.MEDIUM) node.assertIsSelected() else node.assertIsNotSelected()
            node.performClick()
        }
        compose.onNodeWithTag("journey_start").performClick()
        assertEquals(DrawingDifficulty.entries.map { "chooseLevel $it" } + "startDrawing", journey.calls)
    }

    // Beside or between the panels there is no room for the card.
    @Test
    fun smallWindowsOfferTheSameChoice() {
        listOf(DpSize(width = 520.dp, height = 320.dp), DpSize(width = 360.dp, height = 440.dp)).forEach { size ->
            compose.runOnIdle { look = StageLook(size) }
            DrawingDifficulty.entries.forEach { compose.tapDialogButton(hasTestTag("journey_level_${it.stars}")) }
            compose.tapDialogButton(hasTestTag("journey_start"))
            val expected = DrawingDifficulty.entries.map { "chooseLevel $it" } + "startDrawing"
            assertEquals("$size", expected, journey.calls)
            journey.calls.clear()
            pressBack()
            compose.runOnIdle { assertEquals("$size: Back starts nothing", listOf("back"), journey.calls) }
            journey.calls.clear()
        }
        change { it.copy(isChoosing = false) }
        compose.onNodeWithTag("journey_start").assertDoesNotExist()
    }

    @Test
    fun missedTilesStartNothing() {
        compose.onNodeWithTag("journey_paper").performTouchInput { click(Offset(x = 4f, y = centerY)) }
        compose.onNodeWithTag("journey_start").assertIsDisplayed()
        assertEquals(emptyList<String>(), journey.calls)
        compose.runOnIdle { assertTrue(journey.document.isEmpty) }
        // Once the player has started, the finger shows how to draw.
        change { it.copy(isChoosing = false) }
        compose.onNodeWithTag("journey_start").assertDoesNotExist()
        compose.onNodeWithTag("journey_finger").assertIsDisplayed()
        compose.onNodeWithTag("journey_paper").performTouchInput { click(center) }
        compose.runOnIdle { assertEquals(1, journey.document.strokeCount) }
    }

    @Test
    fun cardStaysWhereItIs() {
        listOf(PHONE, PHONE_LANDSCAPE, TABLET).forEach { size ->
            val rooms =
                DrawingDifficulty.entries.map { level ->
                    compose.runOnIdle { look = StageLook(size) }
                    choose(level)
                    compose.waitForIdle()
                    listOf("journey_level_1", "journey_level_3", "journey_start").map {
                        compose.onNodeWithTag(it).fetchSemanticsNode().boundsInRoot
                    }
                }
            assertEquals("The card moves at $size", 1, rooms.distinct().size)
        }
    }

    @Test
    fun headerShowsTheWorthAndTheClock() {
        compose.runOnIdle { journey.document.draw(house) }
        assertHeader(level = R.string.mode_medium, earned = 0, worth = 2)
        compose.onNodeWithTag("fullscreen_time").assertIsDisplayed()
        change { it.copy(isTimeUp = true) }
        assertHeader(level = R.string.mode_medium, earned = 0, worth = 1)
        change { it.copy(guessedStrokes = 3) }
        assertHeader(level = R.string.mode_medium, earned = 2, worth = 2)
        compose.runOnIdle { journey.state = drawingState(bed.atLevel(DrawingDifficulty.EASY)) }
        assertHeader(level = R.string.mode_easy, earned = 0, worth = 1)
        compose.onNodeWithTag("fullscreen_time").assertDoesNotExist()
        compose.runOnIdle { journey.state = drawingState(bed.atLevel(DrawingDifficulty.HARD)) }
        assertHeader(level = R.string.mode_difficult, earned = 0, worth = 3)
    }

    @Test
    fun exampleReplacesTheClock() {
        val sizes = listOf(PHONE, PHONE_LANDSCAPE, TABLET, DpSize(width = 320.dp, height = 280.dp))
        sizes.forEach { size ->
            compose.runOnIdle { look = StageLook(size) }
            listOf(DrawingDifficulty.MEDIUM, DrawingDifficulty.HARD).forEach { level ->
                choose(level)
                assertExample(isThere = false)
                change(level) { it }
                assertExample(isThere = false)
                val before = panels()
                change(level) { it.copy(isHelpShown = true, isStuck = true) }
                assertExample(isThere = false)
                compose.onNodeWithTag("journey_help_keep").assertExists()
                compose.onNodeWithTag("journey_help_example").assertDoesNotExist()
                change(level) { it.copy(isTimeUp = true) }
                assertExample(isThere = true)
                assertEquals("The panels move at $size", before, panels())
                change(level) { it.copy(guessedStrokes = 3) }
                assertExample(isThere = true)
                assertEquals("The panels move at $size", before, panels())
            }
        }
    }

    // Beside the paper or above and below it.
    private fun panels() =
        listOf("journey_side_panel", "journey_header_panel", "journey_tools_panel").flatMap { tag ->
            compose.onAllNodesWithTag(tag).fetchSemanticsNodes().map { it.boundsInRoot }
        }

    private fun assertExample(isThere: Boolean) {
        val (shown, hidden) =
            listOf("journey_example_tile", "fullscreen_time").let { if (isThere) it else it.reversed() }
        compose.onNodeWithTag(shown).assertIsDisplayed()
        compose.onNodeWithTag(hidden).assertDoesNotExist()
    }

    private fun assertHeader(level: Int, earned: Int, worth: Int) {
        compose.onNodeWithTag("journey_level").assertIsDisplayed().assertTextEquals(look.text(level))
        val stars = look.text(R.string.campaign_stars, earned, worth)
        compose.onNodeWithTag("journey_stars").assertIsDisplayed().assert(hasContentDescription(stars))
    }

    @Test
    fun endOfTheTimeOffersTwoWays() {
        compose.runOnIdle { journey.document.draw(house) }
        change { it.copy(isTimeUp = true, isTimeUpShown = true) }
        compose.onNodeWithTag("journey_time_up").assertIsDisplayed()
        // Whoever cannot see the stars hears what each way is worth.
        mapOf("journey_time_keep" to 1, "journey_time_again" to 2).forEach { (tag, stars) ->
            val worth = look.text(R.string.campaign_stars, stars, MAX_STARS)
            compose.onNodeWithTag(tag).assert(hasContentDescription(worth))
        }
        // The drawing stays as it is until the player has answered.
        compose.onNodeWithTag("journey_paper").performTouchInput { click(center) }
        compose.runOnIdle { assertEquals(house.size, journey.document.strokeCount) }
        compose.onNodeWithTag("journey_time_keep").performClick()
        compose.onNodeWithTag("journey_time_again").performClick()
        assertEquals(listOf("keepDrawing", "chooseLevel MEDIUM"), journey.calls)
    }

    @Test
    fun undoStaysOpenForTheOldDrawing() {
        compose.onNodeWithTag("journey_undo").assertIsNotEnabled()
        // The card for the next try is open, and the paper is blank.
        change { it.copy(isChoosing = true, replaced = UnfinishedDrawing("pumpkin", strokes = emptyList())) }
        compose.onNodeWithTag("journey_start").assertIsDisplayed()
        compose.onNodeWithTag("journey_undo").assertIsEnabled().performClick()
        assertEquals(listOf("undo"), journey.calls)
    }

    @Test
    fun lastLookClosesThePaper() {
        compose.runOnIdle { journey.document.draw(house) }
        change { it.copy(lastLookAtMs = 60_000, isChecking = true) }
        compose.onNodeWithTag("journey_time_up").assertDoesNotExist()
        listOf("journey_undo", "journey_clear", "journey_eraser", "journey_done").forEach {
            compose.onNodeWithTag(it).assertIsNotEnabled()
        }
        compose.onNodeWithTag("journey_paper").performTouchInput { click(center) }
        compose.runOnIdle { assertEquals(house.size, journey.document.strokeCount) }
    }

    @Test
    fun everyEndSoundsOnce() {
        val sounds = mutableListOf<RoundOutcome?>()
        compose.runOnIdle { onAnnounce = { sounds += it } }
        change { it.copy(isTimeUp = true, isTimeUpShown = true) }
        compose.waitForIdle()
        change { it.copy(isTimeUp = true, isTimeUpShown = true, isExampleShown = true) }
        compose.waitForIdle()
        change { it.copy(isTimeUp = true) }
        compose.waitForIdle()
        change { it.copy(isTimeUp = true, guessedStrokes = 3, isSuccessShown = true) }
        compose.waitForIdle()
        assertEquals(listOf(RoundOutcome.TIMED_OUT, null, RoundOutcome.RECOGNIZED), sounds)
    }

    private fun choose(level: DrawingDifficulty) = compose.runOnIdle {
        journey.state = drawingState(bed.atLevel(level)) { it.copy(isChoosing = true) }
    }

    private fun change(
        level: DrawingDifficulty = DrawingDifficulty.MEDIUM,
        update: (CampaignAttempt) -> CampaignAttempt,
    ) = compose.runOnIdle { journey.state = drawingState(bed.atLevel(level), change = update) }
}
