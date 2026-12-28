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
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasStateDescription
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import de.koehlerspeyer.games.kritzelguess.R
import de.koehlerspeyer.games.kritzelguess.game.campaign.CampaignEngine
import de.koehlerspeyer.games.kritzelguess.game.campaign.CampaignRoute
import de.koehlerspeyer.games.kritzelguess.game.campaign.MAX_STARS
import de.koehlerspeyer.games.kritzelguess.game.campaign.UnfinishedDrawing
import de.koehlerspeyer.games.kritzelguess.game.campaign.atLevel
import de.koehlerspeyer.games.kritzelguess.game.campaign.maxStars
import de.koehlerspeyer.games.kritzelguess.ml.DrawingDifficulty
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
    fun farmAsksForEveryPicture() {
        compose.onNodeWithTag("journey_request").assert(says(R.string.campaign_draw))
        farm.places.forEach { place ->
            compose.onNodeWithTag("journey_place_${place.id}").assertIsDisplayed().assertIsEnabled()
        }
        compose.onNodeWithTag("journey_place_${farm.places[4].id}").performClick()
        assertEquals(listOf("draw ${farm.places[4].id}"), journey.calls)
    }

    @Test
    fun finishedFarmAsksForNothing() {
        compose.runOnIdle { journey.state = sceneState(farmWithEveryStar()) }
        compose.onNodeWithTag("journey_request").assert(says(R.string.campaign_finished))
        farm.places.forEach { place ->
            compose
                .onNodeWithTag("journey_place_${place.id}")
                .assertIsDisplayed()
                .assert(hasStateDescription(StageLook().text(R.string.campaign_stars, MAX_STARS, MAX_STARS)))
        }
    }

    @Test
    fun filledPlaceShowsItsDrawing() {
        val place = farm.places.first()
        compose.runOnIdle { journey.state = sceneState(farmProgress(finished = 1)) }
        compose.onNodeWithTag("journey_place_${place.id}").performClick()
        compose.onNodeWithTag("journey_placed_drawing").assertIsDisplayed()
        compose.onNodeWithTag("journey_close_drawing").performClick()
        compose.onNodeWithTag("journey_placed_drawing").assertDoesNotExist()
        assertEquals(emptyList<String>(), journey.calls)
        compose.onNodeWithTag("journey_place_${place.id}").performClick()
        compose.onNodeWithTag("journey_draw_again").performClick()
        compose.onNodeWithTag("journey_placed_drawing").assertDoesNotExist()
        assertEquals(listOf("draw ${place.id}"), journey.calls)
    }

    @Test
    fun unfinishedDrawingContinues() {
        val place = farm.places[2]
        val unfinished = mapOf(place.id to UnfinishedDrawing(place.promptId, placedDrawing(place).strokes))
        compose.runOnIdle {
            journey.state = sceneState(farmProgress(finished = 1).copy(unfinished = unfinished, lastPlaceId = place.id))
        }
        // Whoever leaves before the robot has guessed hears that it still waits for more.
        compose.onNodeWithTag("journey_request").assert(says(R.string.campaign_not_guessed))
        compose
            .onNodeWithTag("journey_place_${place.id}")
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
        compose.onNodeWithTag("journey_place_${farm.places[1].id}").assertIsNotEnabled()
        // A finished drawing can still be looked at, but not drawn again.
        compose.onNodeWithTag("journey_place_${farm.places[0].id}").assertIsEnabled().performClick()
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
        compose.onNodeWithTag("journey_place_${begun[1].id}").assertIsEnabled().performClick()
        // The better pumpkin is only half done. It goes on from the pumpkin in the picture.
        compose.onNodeWithTag("journey_place_${begun[0].id}").performClick()
        compose.onNodeWithTag("journey_draw_again").assertIsEnabled().performClick()
        assertEquals(listOf("draw ${begun[1].id}", "draw ${begun[0].id}"), journey.calls)
    }

    @Test
    fun placesShowTheirStars() {
        compose.runOnIdle { journey.state = sceneState(farmProgress(finished = 2)) }
        val twoOfThree = hasStateDescription(StageLook().text(R.string.campaign_stars, 2, MAX_STARS))
        farm.places.take(2).forEach { compose.onNodeWithTag("journey_place_${it.id}").assert(twoOfThree) }
        compose.onNodeWithTag("journey_place_${farm.places[2].id}").assert(!twoOfThree)
        val pictures = StageLook().text(R.string.campaign_pictures, 2, farm.places.size)
        val stars = StageLook().text(R.string.campaign_stars, 4, farm.maxStars)
        compose.onNodeWithTag("journey_goal").assertIsDisplayed().assert(hasContentDescription("$pictures, $stars"))
    }

    @Test
    fun gapsShowTheProposedLevel() {
        val pumpkin = farm.places.first()
        compose.runOnIdle { journey.state = sceneState(farmProgress(listOf(pumpkin.atLevel(DrawingDifficulty.HARD)))) }
        // The one that is there keeps its name, whichever level comes next.
        compose.onNodeWithTag("journey_place_${pumpkin.id}").assert(hasContentDescription("Rabbit", substring = true))
        listOf(DrawingDifficulty.EASY to "Bucket", DrawingDifficulty.HARD to "Goat").forEach { (level, name) ->
            compose.runOnIdle { journey.state = journey.state.run { copy(progress = progress.copy(level = level)) } }
            compose
                .onNodeWithTag("journey_place_${farm.places[1].id}")
                .assert(hasContentDescription(name, substring = true))
        }
    }

    @Test
    fun everyStopPlaysLikeTheFarm() {
        CampaignRoute.stops.drop(1).forEach { stop ->
            journey.calls.clear()
            compose.runOnIdle { journey.state = sceneState(progressAt(stop), stop = stop) }
            compose.onNodeWithTag("journey_request").assert(says(R.string.campaign_draw))
            stop.places.forEach { place ->
                compose.onNodeWithTag("journey_place_${place.id}").assertIsDisplayed().assertIsEnabled().performClick()
            }
            assertEquals(stop.places.map { "draw ${it.id}" }, journey.calls)
            val hard = stop.places.map { it.atLevel(DrawingDifficulty.HARD) }
            compose.runOnIdle { journey.state = sceneState(progressAt(stop, hard), stop = stop) }
            compose.onNodeWithTag("journey_request").assert(says(R.string.campaign_finished))
            hard.forEach { place ->
                val stars = StageLook().text(R.string.campaign_stars, MAX_STARS, MAX_STARS)
                compose
                    .onNodeWithTag("journey_place_${place.id}")
                    .assertIsDisplayed()
                    .assert(hasStateDescription(stars))
            }
        }
    }

    private fun says(id: Int) = hasContentDescription(text(id))

    private fun text(id: Int) = StageLook().text(id)
}
