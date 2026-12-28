/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui.campaign

import android.animation.ValueAnimator
import androidx.activity.ComponentActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import de.koehlerspeyer.games.kritzelguess.game.campaign.CampaignRoute
import de.koehlerspeyer.games.kritzelguess.game.campaign.CampaignStop
import org.junit.Assert.assertEquals
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test

/** Something friendly happens once the drawing for it has landed, and then the journey goes on as before. */
class CampaignSurpriseUiTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    private val journey = FakeJourney()
    private var look by mutableStateOf(StageLook())

    @Before
    fun show() {
        // Without animations, it shows as a picture for a while.
        assumeTrue(ValueAnimator.areAnimatorsEnabled())
        compose.mainClock.autoAdvance = false
        journey.state = sceneState()
        compose.setContent { key(look) { JourneyStage(journey, look) } }
    }

    @Test
    fun everyPictureHasItsSurprise() {
        listOf(StageLook(PHONE), StageLook(TABLET)).forEach { next ->
            CampaignRoute.stops.forEach { stop ->
                compose.runOnUiThread {
                    look = next
                    journey.state = sceneState(progressAt(stop), stop = stop)
                }
                compose.mainClock.advanceTimeByFrame()
                compose.runOnUiThread { journey.state = surprised(stop) }
                compose.mainClock.advanceTimeByFrame()
                repeat(SURPRISE_SECONDS.toInt()) { second ->
                    compose.mainClock.advanceTimeBy(LANDING_MS / 2 + second)
                    compose.onNodeWithTag("journey_surprise").assertIsDisplayed()
                }
                compose.mainClock.advanceTimeBy(SURPRISE_MS.toLong())
                compose.onNodeWithTag("journey_surprise").assertDoesNotExist()
                // It does not start again by itself.
                compose.mainClock.advanceTimeBy(LANDING_MS + SURPRISE_MS)
                compose.onNodeWithTag("journey_surprise").assertDoesNotExist()
            }
        }
    }

    @Test
    fun celebrationWaitsForIt() {
        compose.runOnUiThread {
            journey.state = celebrationState().copy(landedPlaceId = checkNotNull(farm.surprise).placeId)
        }
        compose.mainClock.advanceTimeBy(2 * LANDING_MS)
        compose.onNodeWithTag("journey_surprise").assertIsDisplayed()
        compose.onNodeWithTag("journey_celebration").assertDoesNotExist()
        compose.mainClock.advanceTimeBy(SURPRISE_MS.toLong())
        compose.onNodeWithTag("journey_celebration").assertIsDisplayed()
    }

    @Test
    fun nobodyHasToWaitForItsEnd() {
        compose.runOnUiThread { journey.state = surprised(farm) }
        compose.mainClock.advanceTimeBy(2 * LANDING_MS)
        compose.onNodeWithTag("journey_surprise").assertIsDisplayed()
        // Neither the rain nor the night catches the touch.
        compose.onNodeWithTag("journey_place_${farm.places.first().id}").performClick()
        assertEquals(listOf("draw ${farm.places.first().id}"), journey.calls)
        compose.runOnUiThread { journey.state = drawingState() }
        compose.mainClock.advanceTimeByFrame()
        compose.onNodeWithTag("journey_surprise").assertDoesNotExist()
    }

    private fun surprised(stop: CampaignStop) =
        stop.places
            .filter { it.id == stop.surprise?.placeId }
            .let { sceneState(progressAt(stop, it), stop = stop).copy(landedPlaceId = it.single().id) }
}
