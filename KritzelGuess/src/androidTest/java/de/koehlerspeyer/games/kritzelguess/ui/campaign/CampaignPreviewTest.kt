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
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import de.koehlerspeyer.games.kritzelguess.R
import de.koehlerspeyer.games.kritzelguess.game.campaign.CampaignCelebration
import de.koehlerspeyer.games.kritzelguess.game.campaign.CampaignEngine
import de.koehlerspeyer.games.kritzelguess.game.campaign.CampaignSave
import de.koehlerspeyer.games.kritzelguess.game.campaign.CampaignStage
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test

/** The player decides about the new drawing, and a finished stage is celebrated with the right ways on. */
class CampaignPreviewTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    private val journey = FakeJourney()

    @Before
    fun show() {
        journey.state = previewState()
        compose.setContent { JourneyStage(journey) }
    }

    @Test
    fun previewHasThreeChoices() {
        compose.onNodeWithTag("journey_place_it").performClick()
        compose.onNodeWithTag("journey_draw_again").performClick()
        compose.onNodeWithTag("journey_back").performClick()
        assertEquals(listOf("placeDrawing", "drawAgain", "back"), journey.calls)
        compose.runOnIdle { journey.state = previewState().copy(save = CampaignSave.Saving) }
        listOf("journey_place_it", "journey_draw_again", "journey_back").forEach {
            compose.onNodeWithTag(it).assertIsNotEnabled()
        }
    }

    @Test
    fun newPaperNeedsTheRobot() {
        compose.runOnIdle { journey.state = previewState().copy(engine = CampaignEngine.Unavailable) }
        compose.onNodeWithTag("journey_draw_again").assertIsNotEnabled()
        compose.onNodeWithTag("journey_place_it").assertIsEnabled()
        compose.onNodeWithTag("journey_back").assertIsEnabled()
    }

    @Test
    fun failedSaveCanBeRepeated() {
        compose.runOnIdle { journey.state = previewState().copy(save = CampaignSave.Failed) }
        compose.onNodeWithTag("journey_save_failed").assertIsDisplayed()
        compose.onNodeWithTag("journey_place_it").assertDoesNotExist()
        compose.onNodeWithTag("journey_save_retry").performClick()
        compose.onNodeWithTag("journey_save_cancel").performClick()
        // Away from the preview the same message comes as a dialog.
        compose.runOnIdle { journey.state = mapState(farmProgress(finished = 1)).copy(save = CampaignSave.Failed) }
        compose.onNodeWithTag("journey_save_retry").performClick()
        assertEquals(listOf("retrySave", "cancelSave", "retrySave"), journey.calls)
    }

    @Test
    fun unfinishedVillageKeepsPlayer() {
        compose.runOnIdle { journey.state = celebrationState(CampaignStage.Discover) }
        compose.onNodeWithTag("journey_new_places").assertIsDisplayed()
        compose.onNodeWithTag("journey_next_stop").assert(hasText(text(R.string.campaign_coming_later)))
        compose.onNodeWithTag("journey_travel_on").assertDoesNotExist()
        compose.onNodeWithTag("journey_keep_here").assert(hasText(text(R.string.campaign_keep_here))).performClick()
        compose.onNodeWithTag("journey_to_map").performClick()
        assertEquals(listOf("closeCelebration", "closeCelebration", "openMap"), journey.calls)
    }

    @Test
    fun playableStopCanBeVisited() {
        // Only the farm has a scene so far, so it stands in for the next stop.
        val celebration = CampaignCelebration(farm, CampaignStage.Discover, opened = farm)
        compose.runOnIdle { journey.state = sceneState(farmProgress(finished = 3)).copy(celebration = celebration) }
        compose.onNodeWithTag("journey_travel_on").assertIsDisplayed().performClick()
        compose.onNodeWithTag("journey_keep_here").assertIsDisplayed()
        assertEquals(listOf("closeCelebration", "openStop farm"), journey.calls)
    }

    @Test
    fun lastStageShowsTheWholePicture() {
        compose.runOnIdle { journey.state = celebrationState(CampaignStage.Master) }
        compose.onNodeWithTag("journey_new_places").assertDoesNotExist()
        compose.onNodeWithTag("journey_next_stop").assertDoesNotExist()
        compose.onNodeWithTag("journey_keep_here").assert(hasText(text(R.string.campaign_see_picture)))
        compose.runOnIdle { compose.activity.onBackPressedDispatcher.onBackPressed() }
        assertEquals(listOf("closeCelebration"), journey.calls)
    }

    private fun text(id: Int) = compose.activity.getString(id)
}
