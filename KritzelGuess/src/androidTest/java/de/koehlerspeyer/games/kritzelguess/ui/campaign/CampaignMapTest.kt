/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui.campaign

import androidx.activity.ComponentActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasStateDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import de.koehlerspeyer.games.kritzelguess.R
import de.koehlerspeyer.games.kritzelguess.game.campaign.CampaignRoute
import de.koehlerspeyer.games.kritzelguess.game.campaign.CampaignScreen
import de.koehlerspeyer.games.kritzelguess.game.campaign.CampaignUiState
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test

/** The map leads to the farm, to the stamps and back to Home. */
class CampaignMapTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    private val journey = FakeJourney()
    private var look by mutableStateOf(StageLook())
    private var homes = 0

    @Before
    fun show() {
        compose.setContent { JourneyStage(journey, look) { homes++ } }
    }

    @Test
    fun firstVisitLeadsToTheFarm() {
        compose.onNodeWithTag("journey_first_stop").assertIsDisplayed()
        compose.onNodeWithTag("journey_continue").assertDoesNotExist()
        // Nothing has been drawn that could be deleted.
        compose.onNodeWithTag("journey_clear_all").assertDoesNotExist()
        CampaignRoute.stops.drop(1).forEach { compose.onNodeWithTag("journey_stop_${it.id}").assertIsNotEnabled() }
        compose.onNodeWithTag("journey_stop_farm").assertIsEnabled().performClick()
        assertEquals(listOf("openStop farm"), journey.calls)
    }

    @Test
    fun laterVisitsContinue() {
        compose.runOnIdle { journey.state = mapState(farmProgress(finished = 4)) }
        compose.onNodeWithTag("journey_first_stop").assertDoesNotExist()
        compose.onNodeWithTag("journey_continue").assertIsDisplayed().performClick()
        compose.onNodeWithTag("journey_passport").performClick()
        assertEquals(listOf("openStop farm", "openPassport"), journey.calls)
        // The first stage opened the village, whose picture does not exist yet.
        val village = compose.onNodeWithTag("journey_stop_village")
        village.assertIsNotEnabled().assert(hasText(text(R.string.campaign_coming_later)))
        village.assert(SemanticsMatcher.keyNotDefined(SemanticsProperties.StateDescription))
        compose.onNodeWithTag("journey_stop_forest").assert(hasStateDescription(text(R.string.campaign_locked)))
    }

    @Test
    fun unknownStopLeadsToTheFarm() {
        compose.runOnIdle { journey.state = mapState(farmProgress(finished = 4).copy(lastStopId = "atlantis")) }
        compose.onNodeWithTag("journey_continue").assert(hasText(text(R.string.campaign_stop_farm))).performClick()
        assertEquals(listOf("openStop farm"), journey.calls)
    }

    @Test
    fun unreadableJourneySaysSo() {
        compose.runOnIdle { journey.state = CampaignUiState() }
        compose.onNodeWithTag("journey_unreadable").assertDoesNotExist()
        compose.runOnIdle { journey.state = CampaignUiState(isUnreadable = true) }
        compose.onNodeWithTag("journey_unreadable").assertIsDisplayed()
        compose.onNodeWithTag("journey_map").assertDoesNotExist()
        compose.onNodeWithTag("journey_back").performClick()
        assertEquals(1, homes)
    }

    @Test
    fun clearingAsksFirst() {
        compose.runOnIdle { journey.state = mapState(farmProgress(finished = 1)) }
        compose.onNodeWithTag("journey_clear_all").performClick()
        // The dialog is a window of its own, so it speaks the device's language.
        listOf(R.string.campaign_clear_deleted, R.string.campaign_clear_kept).forEach {
            compose.onNodeWithText(compose.activity.getString(it)).assertIsDisplayed()
        }
        compose.onNodeWithTag("journey_clear_cancel").performClick()
        compose.onNodeWithTag("journey_clear_confirm").assertDoesNotExist()
        assertEquals(emptyList<String>(), journey.calls)
        compose.onNodeWithTag("journey_clear_all").performClick()
        compose.onNodeWithTag("journey_clear_confirm").performClick()
        compose.onNodeWithTag("journey_clear_confirm").assertDoesNotExist()
        assertEquals(listOf("clearJourney"), journey.calls)
    }

    @Test
    fun oldFilesCanBeDeleted() {
        compose.runOnIdle { journey.state = mapState().copy(hasOldFiles = true) }
        compose.onNodeWithTag("journey_first_stop").assertIsDisplayed()
        compose.onNodeWithTag("journey_clear_all").performClick()
        compose.onNodeWithTag("journey_clear_confirm").performClick()
        assertEquals(listOf("clearJourney"), journey.calls)
    }

    @Test
    fun stopsReadAsAList() {
        listOf(PHONE, PHONE_LANDSCAPE, TABLET).forEach { size ->
            compose.runOnIdle { look = StageLook(size) }
            val order =
                CampaignRoute.stops.map { stop ->
                    val node = compose.onNodeWithTag("journey_stop_${stop.id}").fetchSemanticsNode()
                    node.config[SemanticsProperties.TraversalIndex]
                }
            assertEquals(order.sorted().distinct(), order)
        }
        val list = SemanticsMatcher.keyIsDefined(SemanticsProperties.CollectionInfo)
        val stops = list and hasAnyDescendant(hasTestTag("journey_stop_farm"))
        val info = compose.onNode(stops).fetchSemanticsNode().config[SemanticsProperties.CollectionInfo]
        assertEquals(CampaignRoute.stops.size, info.rowCount)
    }

    @Test
    fun backLeadsHomeOnlyFromTheMap() {
        compose.runOnIdle { journey.state = mapState().copy(screen = CampaignScreen.Passport) }
        systemBack()
        assertEquals("back" to 0, journey.calls.single() to homes)
        compose.runOnIdle { journey.state = mapState() }
        systemBack()
        assertEquals(1, homes)
        compose.onNodeWithTag("journey_back").performClick()
        assertEquals(2, homes)
    }

    private fun systemBack() = compose.runOnIdle { compose.activity.onBackPressedDispatcher.onBackPressed() }

    private fun text(id: Int) = look.text(id)
}
