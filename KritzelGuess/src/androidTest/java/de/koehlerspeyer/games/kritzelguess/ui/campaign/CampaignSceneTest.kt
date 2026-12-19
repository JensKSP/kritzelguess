/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui.campaign

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.assertContentDescriptionEquals
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.toSize
import androidx.test.platform.app.InstrumentationRegistry
import de.koehlerspeyer.games.kritzelguess.R
import de.koehlerspeyer.games.kritzelguess.data.DoodleNames
import de.koehlerspeyer.games.kritzelguess.drawing.Stroke
import de.koehlerspeyer.games.kritzelguess.drawing.StrokePoint
import de.koehlerspeyer.games.kritzelguess.game.campaign.CampaignPreview
import de.koehlerspeyer.games.kritzelguess.game.campaign.CampaignProgress
import de.koehlerspeyer.games.kritzelguess.game.campaign.CampaignRoute
import de.koehlerspeyer.games.kritzelguess.game.campaign.PlacedDrawing
import de.koehlerspeyer.games.kritzelguess.game.campaign.PlacementOutcome
import de.koehlerspeyer.games.kritzelguess.ui.theme.KritzelGuessTheme
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class CampaignSceneTest {
    @get:Rule val compose = createComposeRule()

    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val names = DoodleNames(context)
    private val places = CampaignRoute.farm.places
    private var progress by mutableStateOf(CampaignProgress())
    private var preview by mutableStateOf<CampaignPreview?>(null)
    private var direction by mutableStateOf(LayoutDirection.Ltr)
    private val opened = mutableListOf<String>()

    @Test
    fun openStagesShowTheirButtons() {
        showScene(isInteractive = true)
        listOf(0, 1, 3, 6, 9).forEach { drawn ->
            compose.runOnIdle { progress = progress(drawn) }
            val visible = if (drawn == places.size) places.size else (drawn / STAGE + 1) * STAGE
            places.forEachIndexed { index, place ->
                val button = compose.onNodeWithTag("journey_place_${place.id}")
                if (index < visible) {
                    button
                        .assertContentDescriptionEquals(description(place.promptId, isDrawn = index < drawn))
                        .assertWidthIsAtLeast(48.dp)
                        .assertHeightIsAtLeast(48.dp)
                    val semantics = button.fetchSemanticsNode().config
                    assertEquals(Role.Button, semantics[SemanticsProperties.Role])
                    assertEquals(index.toFloat(), semantics[SemanticsProperties.TraversalIndex])
                } else {
                    button.assertDoesNotExist()
                }
            }
        }
    }

    @Test
    fun wholeRoomOpensItsPlace() {
        showScene(isInteractive = true)
        compose.runOnIdle { progress = progress(STAGE) }
        val visible = places.take(2 * STAGE)
        visible.forEach { compose.onNodeWithTag("journey_place_${it.id}").performClick() }
        compose.runOnIdle { assertEquals(visible.map { it.id }, opened) }
    }

    @Test
    fun smallPictureKeepsPlacesApart() {
        val size = DpSize(width = 240.dp, height = 200.dp)
        showScene(isInteractive = true, size = size)
        compose.runOnIdle { progress = progress(places.size) }
        val pixels = compose.onNodeWithTag(SCENE).fetchSemanticsNode().size.toSize()
        val layout = SceneLayout(FarmScene.arrangementFor(pixels), pixels)
        LayoutDirection.entries.forEach { next ->
            compose.runOnIdle { direction = next }
            places.forEach { place ->
                val room = checkNotNull(layout.room(place.id)).deflate(2f)
                val edges = listOf(room.center, room.topCenter, room.bottomCenter, room.centerLeft, room.centerRight)
                edges.forEach { point ->
                    compose.runOnIdle { opened.clear() }
                    compose.onNodeWithTag(SCENE).performTouchInput { click(point) }
                    compose.runOnIdle { assertEquals("$next $point", listOf(place.id), opened) }
                }
            }
        }
    }

    @Test
    fun pictureIgnoresTheDirection() {
        // The shapes of the gaps are read in the background. Both pictures need them from the start.
        runBlocking { places.forEach { loadPromptOutline(context.assets, it.promptId) } }
        showScene(isInteractive = false)
        compose.runOnIdle {
            progress = progress(STAGE)
            preview = CampaignPreview(places[STAGE], drawing(places[STAGE].promptId))
        }
        val pictures =
            LayoutDirection.entries.map { next ->
                compose.runOnIdle { direction = next }
                val picture = compose.onNodeWithTag(SCENE).captureToImage()
                picture.toPixelMap().buffer.toList()
            }
        assertEquals(1, pictures.distinct().size)
        assertTrue(pictures.first().distinct().size > 2)
    }

    @Test
    fun sceneWithoutActionsIsAPicture() {
        showScene(isInteractive = false)
        val empty = context.getString(R.string.campaign_scene_farm_empty)
        compose.onNodeWithTag(SCENE).assertContentDescriptionEquals(empty)
        compose.onAllNodes(hasClickAction()).assertCountEquals(0)

        // A drawing that is only shown for approval is part of the picture, too.
        compose.runOnIdle { preview = CampaignPreview(places.first(), drawing(places.first().promptId)) }
        val withRabbit = context.getString(R.string.campaign_scene_farm_drawn, names.displayName("rabbit"))
        compose.onNode(hasContentDescription(withRabbit)).assertExists()
        compose.onAllNodesWithTag("journey_place_${places.first().id}").assertCountEquals(0)
        val role = compose.onNodeWithTag(SCENE).fetchSemanticsNode().config.getOrNull(SemanticsProperties.Role)
        assertEquals(Role.Image, role)
    }

    @Test
    fun shapesAreTracedOnce() = runBlocking {
        places.forEach { assertNotNull(it.promptId, loadPromptOutline(context.assets, it.promptId)) }
        val first = loadPromptOutline(context.assets, "silo")
        assertSame(first, loadPromptOutline(context.assets, "silo"))
        assertNull(loadPromptOutline(context.assets, "no_such_prompt"))
    }

    @Test
    fun everyStopHasATopicPicture() {
        assertEquals(CampaignRoute.stops.map { it.id }.toSet(), TopicPictures.keys)
        // All pictures, stamps and shapes must also draw in a space without any room.
        compose.setContent {
            KritzelGuessTheme {
                Box {
                    CampaignRoute.stops.forEach { stop ->
                        listOf(0.dp, 48.dp).forEach { size ->
                            StopPicture(stop.id, Modifier.size(size))
                            (0..STAGE).forEach { CampaignStamp(stop.id, details = it, modifier = Modifier.size(size)) }
                            PromptShape("chicken_coop", Modifier.size(size))
                        }
                        CampaignSceneView(CampaignPicture(stop, CampaignProgress()), Modifier.size(0.dp))
                    }
                }
            }
        }
        compose.waitForIdle()
    }

    private fun description(promptId: String, isDrawn: Boolean): String {
        val name = names.displayName(promptId)
        return if (isDrawn) {
            context.getString(R.string.campaign_scene_place_drawn, name)
        } else {
            context.getString(R.string.campaign_scene_place_missing, name)
        }
    }

    private fun showScene(isInteractive: Boolean, size: DpSize = PHONE) {
        compose.setContent {
            // The window of a small test device may not have room for a phone's full density.
            CompositionLocalProvider(
                LocalDensity provides Density(density = 1.5f),
                LocalLayoutDirection provides direction,
            ) {
                KritzelGuessTheme {
                    Box(Modifier.requiredSize(size)) {
                        CampaignSceneView(
                            picture =
                                CampaignPicture(
                                    stop = CampaignRoute.farm,
                                    progress = progress,
                                    preview = preview,
                                    highlightedPlaceId = places.first().id,
                                ),
                            modifier = Modifier.requiredSize(size).testTag(SCENE),
                            onPlace = if (isInteractive) { id -> opened += id } else null,
                        )
                    }
                }
            }
        }
    }

    private fun progress(drawn: Int) =
        CampaignProgress(placed = places.take(drawn).associate { it.id to drawing(it.promptId) })

    private fun drawing(promptId: String) =
        PlacedDrawing(
            promptId = promptId,
            strokes =
                listOf(
                    Stroke(
                        points =
                            listOf(100f to 200f, 800f to 300f, 400f to 900f).map { (x, y) ->
                                StrokePoint(x = x, y = y, timestampMs = 0)
                            },
                        width = 24f,
                    ),
                ),
            outcome = PlacementOutcome.Guessed,
        )

    private companion object {
        const val SCENE = "scene"
        const val STAGE = 3
        val PHONE = DpSize(width = 360.dp, height = 480.dp)
    }
}
