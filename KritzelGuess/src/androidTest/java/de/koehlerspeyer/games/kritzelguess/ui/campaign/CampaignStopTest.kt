/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui.campaign

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasStateDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import de.koehlerspeyer.games.kritzelguess.R
import de.koehlerspeyer.games.kritzelguess.game.campaign.CampaignEngine
import de.koehlerspeyer.games.kritzelguess.game.campaign.CampaignStage
import de.koehlerspeyer.games.kritzelguess.game.campaign.MAX_STARS
import de.koehlerspeyer.games.kritzelguess.game.campaign.UnfinishedDrawing
import de.koehlerspeyer.games.kritzelguess.game.campaign.placesIn
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test

/** The farm asks for one stage at a time, and its prompts open the paper. */
class CampaignStopTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    private val journey = FakeJourney()

    @Before
    fun show() {
        journey.state = sceneState()
        compose.setContent { JourneyStage(journey) }
    }

    @Test
    fun firstStageAsksForThreeThings() {
        compose.onNodeWithTag("journey_request").assert(hasAnyText(R.string.campaign_farm_discover))
        val (open, closed) = farm.places.partition { it.stage == CampaignStage.Discover }
        open.forEach { place ->
            compose
                .onNodeWithTag("journey_prompt_${place.id}")
                .assertIsDisplayed()
                .assertIsEnabled()
                .assert(hasStateDescription(text(R.string.campaign_place_missing)))
        }
        closed.forEach { compose.onNodeWithTag("journey_prompt_${it.id}").assertDoesNotExist() }
        compose.onNodeWithTag("journey_prompt_${open[1].id}").performClick()
        assertEquals(listOf("draw ${open[1].id}"), journey.calls)
    }

    @Test
    fun nextStageComesFirst() {
        compose.runOnIdle { journey.state = sceneState(farmProgress(finished = 3)) }
        compose.onNodeWithTag("journey_request").assert(hasAnyText(R.string.campaign_farm_explore))
        farm.placesIn(CampaignStage.Explore).forEach {
            compose.onNodeWithTag("journey_prompt_${it.id}").assertIsDisplayed()
        }
        farm.placesIn(CampaignStage.Discover).forEach { place ->
            compose
                .onNodeWithTag("journey_prompt_${place.id}")
                .performScrollTo()
                .assertIsDisplayed()
                .assert(hasStateDescription(text(R.string.campaign_place_done)))
        }
        compose.runOnIdle { journey.state = sceneState(farmProgress(finished = 9)) }
        compose.onNodeWithTag("journey_request").assert(hasAnyText(R.string.campaign_farm_finished))
    }

    @Test
    fun filledPlaceShowsItsDrawing() {
        val place = farm.places.first()
        compose.runOnIdle { journey.state = sceneState(farmProgress(finished = 1)) }
        compose.onNodeWithTag("journey_prompt_${place.id}").performClick()
        compose.onNodeWithTag("journey_placed_drawing").assertIsDisplayed()
        compose.onNodeWithTag("journey_close_drawing").performClick()
        compose.onNodeWithTag("journey_placed_drawing").assertDoesNotExist()
        assertEquals(emptyList<String>(), journey.calls)
        compose.onNodeWithTag("journey_prompt_${place.id}").performClick()
        compose.onNodeWithTag("journey_draw_again").performClick()
        compose.onNodeWithTag("journey_placed_drawing").assertDoesNotExist()
        assertEquals(listOf("draw ${place.id}"), journey.calls)
    }

    @Test
    fun unfinishedDrawingContinues() {
        val place = farm.places[2]
        val unfinished = mapOf(place.id to UnfinishedDrawing(place.promptId, placedDrawing(place).strokes))
        compose.runOnIdle { journey.state = sceneState(farmProgress(finished = 1).copy(unfinished = unfinished)) }
        compose
            .onNodeWithTag("journey_prompt_${place.id}")
            .assert(hasStateDescription(text(R.string.campaign_place_started)))
            .performClick()
        assertEquals(listOf("draw ${place.id}"), journey.calls)
    }

    @Test
    fun missingRobotKeepsThePictures() {
        compose.runOnIdle { journey.state = sceneState(farmProgress(finished = 1), CampaignEngine.Loading) }
        compose.onNodeWithTag("journey_engine_notice").assertIsDisplayed()
        compose.onNodeWithTag("journey_engine_retry").assertDoesNotExist()
        compose.runOnIdle { journey.state = sceneState(farmProgress(finished = 1), CampaignEngine.Unavailable) }
        compose.onNodeWithTag("journey_engine_retry").assertIsDisplayed().performClick()
        assertEquals(listOf("retryEngine"), journey.calls)
        listOf("prompt", "place").forEach { part ->
            compose.onNodeWithTag("journey_${part}_${farm.places[0].id}").assertIsEnabled()
            compose.onNodeWithTag("journey_${part}_${farm.places[1].id}").assertIsNotEnabled()
        }
        // A finished drawing can still be looked at, but not drawn again.
        compose.onNodeWithTag("journey_prompt_${farm.places[0].id}").assertIsEnabled().performClick()
        compose.onNodeWithTag("journey_draw_again").assertIsNotEnabled()
        compose.onNodeWithTag("journey_close_drawing").performClick()
        compose.runOnIdle { journey.state = sceneState(farmProgress(finished = 1)) }
        compose.onNodeWithTag("journey_engine_notice").assertDoesNotExist()
    }

    @Test
    fun begunDrawingNeedsNoRobot() {
        val begun = listOf(farm.places[0], farm.places[1])
        val unfinished = begun.associate { it.id to UnfinishedDrawing(it.promptId, placedDrawing(it).strokes) }
        val progress = farmProgress(finished = 1).copy(unfinished = unfinished)
        compose.runOnIdle { journey.state = sceneState(progress, CampaignEngine.Unavailable) }
        compose.onNodeWithTag("journey_prompt_${begun[1].id}").assertIsEnabled().performClick()
        // The better rabbit is only half done. It goes on from the rabbit in the picture.
        compose.onNodeWithTag("journey_prompt_${begun[0].id}").performClick()
        compose.onNodeWithTag("journey_draw_again").assertIsEnabled().performClick()
        assertEquals(listOf("draw ${begun[1].id}", "draw ${begun[0].id}"), journey.calls)
    }

    @Test
    fun cardsShowTheStars() {
        compose.runOnIdle { journey.state = sceneState(farmProgress(finished = 2)) }
        val twoOfThree = StageLook().text(R.string.campaign_stars, 2, MAX_STARS)
        farm.places.take(2).forEach {
            compose.onNodeWithTag("journey_prompt_${it.id}").assert(hasContentDescription(twoOfThree))
        }
        compose.onNodeWithTag("journey_prompt_${farm.places[2].id}").assert(!hasContentDescription(twoOfThree))
        val needed = StageLook().text(R.string.campaign_stars_needed, 4, 6)
        compose.onNodeWithTag("journey_star_goal").assertIsDisplayed().assert(hasContentDescription(needed))
        // Once the way is open, the sign counts all the stars of the farm.
        compose.runOnIdle { journey.state = sceneState(farmProgress(finished = 3)) }
        val all = StageLook().text(R.string.campaign_stars, 6, 27)
        compose.onNodeWithTag("journey_star_goal").assert(hasContentDescription(all))
    }

    @Test
    fun nightOffersANewDay() {
        compose.onNodeWithTag("journey_new_day").assertDoesNotExist()
        compose.runOnIdle { journey.state = nightState() }
        compose.onNodeWithTag("journey_request").assert(hasAnyText(R.string.campaign_night))
        // Drawing on at night is allowed as well.
        compose.onNodeWithTag("journey_prompt_${farm.places[1].id}").assertIsEnabled().performClick()
        compose.onNodeWithTag("journey_new_day").assertIsDisplayed().performClick()
        assertEquals(listOf("draw ${farm.places[1].id}", "startNewDay"), journey.calls)
    }

    private fun hasAnyText(id: Int) = hasAnyDescendant(hasText(text(id)))

    private fun text(id: Int) = StageLook().text(id)
}
