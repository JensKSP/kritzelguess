/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui.campaign

import android.animation.ValueAnimator
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import de.koehlerspeyer.games.kritzelguess.R
import de.koehlerspeyer.games.kritzelguess.game.campaign.CampaignCelebration
import de.koehlerspeyer.games.kritzelguess.game.campaign.CampaignSave
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test

/** A finished stop is celebrated with the right ways on, and nothing that failed to save gets lost. */
class CampaignCelebrationTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    private val journey = FakeJourney()

    @Before
    fun show() {
        journey.state = mapState()
        compose.setContent { JourneyStage(journey) }
    }

    @Test
    fun failedSaveCanBeRepeated() {
        // The drawing on its way into the picture, and a journey that could not be deleted.
        listOf(drawingState(), mapState(farmProgress(finished = 1))).forEach { state ->
            compose.runOnIdle {
                journey.calls.clear()
                journey.state = state.copy(save = CampaignSave.Failed)
            }
            compose.onNodeWithTag("journey_save_failed").assertIsDisplayed()
            compose.onNodeWithTag("journey_save_retry").performClick()
            compose.onNodeWithTag("journey_save_cancel").performClick()
            assertEquals(listOf("retrySave", "cancelSave"), journey.calls)
        }
    }

    @Test
    fun lastPictureLandsFirst() {
        compose.mainClock.autoAdvance = false
        compose.runOnUiThread {
            journey.state = celebrationState().copy(landedPlaceId = farm.places.last().id)
        }
        compose.mainClock.advanceTimeBy(LANDING_MS / 2)
        // Android's setting for animations decides whether there is anything to wait for.
        if (ValueAnimator.areAnimatorsEnabled()) {
            compose.onNodeWithTag("journey_celebration").assertDoesNotExist()
            compose.onNodeWithTag("journey_place_${farm.places.first().id}").performClick()
        }
        compose.mainClock.advanceTimeBy(LANDING_MS)
        compose.onNodeWithTag("journey_celebration").assertIsDisplayed()
        assertEquals(emptyList<String>(), journey.calls)
    }

    @Test
    fun nextStopCanBeVisited() {
        compose.runOnIdle { journey.state = celebrationState() }
        compose.onNodeWithTag("journey_next_stop").assertIsDisplayed()
        compose.onNodeWithTag("journey_keep_here").assertIsDisplayed()
        compose.onNodeWithTag("journey_travel_on").assertIsDisplayed().performClick()
        assertEquals(listOf("closeCelebration", "openStop village"), journey.calls)
    }

    @Test
    fun lastStopOpensNoOther() {
        compose.runOnIdle { journey.state = celebrationState().copy(celebration = CampaignCelebration(farm)) }
        compose.onNodeWithTag("journey_next_stop").assertDoesNotExist()
        compose.onNodeWithTag("journey_travel_on").assertDoesNotExist()
        compose.onNodeWithTag("journey_keep_here").assert(hasText(text(R.string.campaign_see_picture))).performClick()
        compose.onNodeWithTag("journey_to_map").performClick()
        compose.runOnIdle { compose.activity.onBackPressedDispatcher.onBackPressed() }
        val close = "closeCelebration"
        assertEquals(listOf(close, close, "openMap", close), journey.calls)
    }

    private fun text(id: Int) = StageLook().text(id)
}
