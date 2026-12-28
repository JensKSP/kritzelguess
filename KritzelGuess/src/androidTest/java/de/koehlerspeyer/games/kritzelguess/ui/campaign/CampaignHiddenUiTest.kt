/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui.campaign

import androidx.activity.ComponentActivity
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import de.koehlerspeyer.games.kritzelguess.R
import de.koehlerspeyer.games.kritzelguess.game.campaign.CampaignRoute
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test

/** Something looks odd in every picture. Whoever touches it finds one more drawing. */
class CampaignHiddenUiTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    private val journey = FakeJourney()
    private val ladder = checkNotNull(farm.hidden)

    @Before
    fun show() {
        journey.state = sceneState()
        compose.setContent { JourneyStage(journey) }
    }

    @Test
    fun oddSpotOpensThePaper() {
        val hidden =
            CampaignRoute.stops.map { stop ->
                val extra = checkNotNull(stop.hidden)
                compose.runOnIdle { journey.state = sceneState(progressAt(stop), stop = stop) }
                // It never tells what to draw there.
                compose
                    .onNodeWithTag("journey_place_${extra.id}")
                    .assertIsDisplayed()
                    .assert(hasContentDescription(StageLook().text(R.string.campaign_scene_clue)))
                    .performClick()
                extra
            }
        assertEquals(hidden.map { "draw ${it.id}" }, journey.calls)
    }

    @Test
    fun foundDrawingStaysInThePicture() {
        compose.runOnIdle { journey.state = sceneState(farmProgress(farm.places.take(1) + ladder)) }
        val hasNoStars = SemanticsMatcher.keyNotDefined(SemanticsProperties.StateDescription)
        compose
            .onNodeWithTag("journey_place_${ladder.id}")
            .assert(hasContentDescription("Ladder", substring = true))
            .assert(hasNoStars)
            .performClick()
        compose.onNodeWithTag("journey_placed_drawing").assertIsDisplayed()
        compose.onNode(hasContentDescription(StageLook().text(R.string.campaign_stars, 1, 3))).assertDoesNotExist()
        compose.onNodeWithTag("journey_draw_again").performClick()
        assertEquals(listOf("draw ${ladder.id}"), journey.calls)
        // The pictures and stars at the top are those of the farm alone.
        val pictures = StageLook().text(R.string.campaign_pictures, 1, 6)
        val stars = StageLook().text(R.string.campaign_stars, 2, 18)
        compose.onNodeWithTag("journey_goal").assert(hasContentDescription("$pictures, $stars"))
    }

    @Test
    fun paperOffersNoChoice() {
        compose.runOnIdle { journey.state = drawingState(ladder) { it.copy(isChoosing = true) } }
        listOf("journey_level_1", "journey_level", "journey_stars", "fullscreen_time").forEach {
            compose.onNodeWithTag(it).assertDoesNotExist()
        }
        compose.onNodeWithTag("journey_start").assertIsDisplayed().performClick()
        assertEquals(listOf("startDrawing"), journey.calls)
        compose.runOnIdle {
            journey.state = drawingState(ladder) { it.copy(guessedStrokes = 3, isSuccessShown = true) }
        }
        compose.onNodeWithTag("journey_success_bubble").assertIsDisplayed()
        compose.onNodeWithTag("journey_earned_stars").assertDoesNotExist()
        compose.onNodeWithTag("journey_place_it").assertIsDisplayed()
    }
}
