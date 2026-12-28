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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import de.koehlerspeyer.games.kritzelguess.R
import de.koehlerspeyer.games.kritzelguess.game.campaign.CampaignRoute
import de.koehlerspeyer.games.kritzelguess.game.campaign.CampaignUiState
import de.koehlerspeyer.games.kritzelguess.game.campaign.maxStars
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test

/** The map leads to the farm and back to Home. */
class CampaignMapTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    private val journey = FakeJourney()
    private var look by mutableStateOf(StageLook())
    private var homes = 0

    @Before
    fun show() {
        compose.setContent { JourneyStage(journey, look, onHome = { homes++ }) }
    }

    @Test
    fun firstVisitLeadsToTheFarm() {
        val start = compose.onNodeWithTag("journey_continue").assertIsDisplayed()
        start.assert(hasText(text(R.string.profile_welcome_confirm))).performClick()
        assertStopsAreOpen(count = 1)
        compose.onNodeWithTag("journey_stop_farm").assertIsEnabled().performClick()
        assertEquals(listOf("openStop farm", "openStop farm"), journey.calls)
    }

    @Test
    fun laterVisitsContinue() {
        compose.runOnIdle { journey.state = mapState(farmProgress(finished = 4)) }
        val further = compose.onNodeWithTag("journey_continue").assertIsDisplayed()
        further.assert(hasText(text(R.string.campaign_continue))).performClick()
        assertEquals(listOf("openStop farm"), journey.calls)
        assertStopsAreOpen(count = 1)
        // The finished farm opens the village.
        compose.runOnIdle { journey.state = mapState(farmProgress(farm.places.size)) }
        assertStopsAreOpen(count = 2)
        further.performClick()
        assertEquals(listOf("openStop farm", "openStop village"), journey.calls)
    }

    private fun assertStopsAreOpen(count: Int) =
        CampaignRoute.stops.forEachIndexed { index, stop ->
            val sign = compose.onNodeWithTag("journey_stop_${stop.id}").assertIsDisplayed()
            if (index < count) sign.assertIsEnabled() else sign.assertIsNotEnabled()
        }

    @Test
    fun unknownStopLeadsToTheFarm() {
        compose.runOnIdle { journey.state = mapState(farmProgress(finished = 4).copy(lastStopId = "atlantis")) }
        compose.onNodeWithTag("journey_continue").assert(hasText(text(R.string.campaign_continue))).performClick()
        assertEquals(listOf("openStop farm"), journey.calls)
    }

    @Test
    fun signsCountPicturesAndStars() {
        val farmSign = compose.onNodeWithTag("journey_stop_farm")
        listOf(0, 4, farm.places.size).forEach { finished ->
            compose.runOnIdle { journey.state = mapState(farmProgress(finished)) }
            val pictures = look.text(R.string.campaign_pictures, finished, farm.places.size)
            val stars = look.text(R.string.campaign_stars, 2 * finished, farm.maxStars)
            farmSign.assert(hasContentDescription("$pictures, $stars"))
        }
    }

    @Test
    fun housesOpenTheirStop() {
        listOf(PHONE, TABLET).forEach { size ->
            compose.runOnIdle { look = StageLook(size) }
            // Above the drawings of the farm, where only the houses are.
            val sign = bounds("journey_stop_farm")
            val map = compose.onNodeWithTag("journey_map")
            map.performTouchInput { click(Offset(x = sign.center.x, y = height * if (size == PHONE) .8f else .7f)) }
        }
        assertEquals(listOf("openStop farm", "openStop farm"), journey.calls)
    }

    @Test
    fun nothingOnTheMapOverlaps() {
        val tags = CampaignRoute.stops.map { "journey_stop_${it.id}" } + listOf("journey_back", "journey_continue")
        val looks =
            listOf(PHONE, PHONE_LANDSCAPE, TABLET).flatMap { size ->
                listOf("en", "de", "es", "fr", "in", "ja", "pt-BR").map { StageLook(size, it) }
            } + StageLook(PHONE, locale = "de", fontScale = 1.3f)
        val found = looks.flatMap { next ->
            listOf(0, 1, farm.places.size).flatMap { finished ->
                compose.runOnIdle {
                    look = next
                    journey.state = mapState(farmProgress(finished))
                }
                val screen = bounds("journey_map")
                val rooms = tags.associateWith { bounds(it).deflate(1f) }
                val outside = rooms.filterValues { it != it.intersect(screen) }.keys.map { "$it leaves the map" }
                val pairs = tags.flatMapIndexed { index, tag -> tags.drop(index + 1).map { tag to it } }
                val covered = pairs.filter { (one, other) -> rooms.getValue(one).overlaps(rooms.getValue(other)) }
                (outside + covered).map { "$next $finished: $it" }
            }
        }
        assertEquals(emptyList<String>(), found)
    }

    private fun bounds(tag: String) = compose.onNodeWithTag(tag).fetchSemanticsNode().boundsInRoot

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
    fun stopsReadAsAList() {
        listOf(PHONE, PHONE_LANDSCAPE, TABLET).forEach { size ->
            compose.runOnIdle { look = StageLook(size) }
            val tags = CampaignRoute.stops.map { "journey_stop_${it.id}" }
            val order = tags.map {
                compose.onNodeWithTag(it).fetchSemanticsNode().config[SemanticsProperties.TraversalIndex]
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
        compose.runOnIdle { journey.state = sceneState() }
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
