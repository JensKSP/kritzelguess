/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess

import android.util.Log
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasStateDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModelProvider
import androidx.test.espresso.Espresso.pressBack
import de.koehlerspeyer.games.kritzelguess.data.CampaignRepository
import de.koehlerspeyer.games.kritzelguess.data.DrawingCollectionRepository
import de.koehlerspeyer.games.kritzelguess.drawing.DrawingSnapshot
import de.koehlerspeyer.games.kritzelguess.drawing.Stroke
import de.koehlerspeyer.games.kritzelguess.drawing.StrokePoint
import de.koehlerspeyer.games.kritzelguess.game.AppRoute
import de.koehlerspeyer.games.kritzelguess.game.GameViewModel
import de.koehlerspeyer.games.kritzelguess.game.campaign.CampaignEngine
import de.koehlerspeyer.games.kritzelguess.game.campaign.CampaignPlace
import de.koehlerspeyer.games.kritzelguess.game.campaign.CampaignRoute
import de.koehlerspeyer.games.kritzelguess.game.campaign.CampaignScreen
import de.koehlerspeyer.games.kritzelguess.game.campaign.CampaignStage
import de.koehlerspeyer.games.kritzelguess.game.campaign.CampaignUiState
import de.koehlerspeyer.games.kritzelguess.game.campaign.CampaignViewModel
import de.koehlerspeyer.games.kritzelguess.game.campaign.PlacementOutcome
import de.koehlerspeyer.games.kritzelguess.game.campaign.placesIn
import de.koehlerspeyer.games.kritzelguess.game.campaign.stampDetails
import de.koehlerspeyer.games.kritzelguess.game.campaign.starsToTravel
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.RuleChain

/** The picture journey as a player sees it, with real touch input, the bundled model and the real saved file. */
class CampaignFlowTest {
    private val compose = createAndroidComposeRule<MainActivity>()

    // The journey is deleted before the activity starts and after it has closed.
    @get:Rule val rules: RuleChain = RuleChain.outerRule(EmptyJourney()).around(compose)

    private val game
        get() = ViewModelProvider(compose.activity)[GameViewModel::class.java]

    private val journey
        get() = ViewModelProvider(compose.activity)[CampaignViewModel::class.java]

    @Test
    fun wholeFarm() {
        openFarm()
        CampaignStage.entries.forEach { stage ->
            val places = CampaignRoute.farm.placesIn(stage)
            places.forEach { compose.onNodeWithTag("journey_prompt_${it.id}").assertExists() }
            val closed = CampaignRoute.farm.places.filter { it.stage > stage }
            closed.forEach { compose.onNodeWithTag("journey_prompt_${it.id}").assertDoesNotExist() }
            places.forEachIndexed { index, place ->
                trace(place)
                acceptDrawing()
                tap("journey_place_it")
                awaitState { it.progress.placed[place.id] != null && it.screen is CampaignScreen.Scene }
                val celebration = journey.state.value.celebration
                assertEquals(stage.takeIf { index == places.lastIndex }, celebration?.stage)
                // Good drawings can open the village before the stage is finished.
                if (celebration != null && celebration.stage == null) leaveCelebration()
            }
            compose.onNodeWithTag("journey_celebration").assertIsDisplayed()
            assertEquals(stage.ordinal + 1, journey.state.value.progress.stampDetails(CampaignRoute.farm))
            leaveCelebration()
        }
        val before = journey.state.value.progress
        val outcomes = before.placed.mapValues { it.value.outcome }
        Log.i("KritzelGuess", "Farm outcomes: $outcomes")
        val stars = before.placed.mapValues { it.value.stars }
        Log.i("KritzelGuess", "Farm stars: $stars")
        // Only a drawing that the robot knew earns stars.
        before.placed.forEach { (id, drawing) ->
            assertEquals("$id: $drawing", drawing.outcome == PlacementOutcome.Guessed, drawing.stars > 0)
        }
        assertEquals(CampaignRoute.farm.places.map { it.id }.toSet(), before.placed.keys)
        assertTrue("The robot never guessed a drawing: $outcomes", PlacementOutcome.Guessed in outcomes.values)
        assertEquals(stars.values.sum() >= CampaignRoute.farm.starsToTravel, "village" in before.openedStops)
        assertEquals(before.placed, savedJourney().placed)
        compose.activityRule.scenario.recreate()
        compose.onNodeWithTag("journey_scene").assertIsDisplayed()
        assertEquals(before.placed, journey.state.value.progress.placed)
    }

    @Test
    fun useMyDrawingWhenStuck() {
        openFarm()
        val place = CampaignRoute.farm.places.first()
        openPaper(place)
        compose.onNodeWithTag("journey_help").performClick()
        compose.onNodeWithTag("journey_help_use").assertIsNotEnabled()
        compose.onNodeWithTag("journey_help_example").performClick()
        awaitTag("journey_example")
        pressBack()
        awaitGone("journey_example")
        val area = DrawingTraceArea.read(paper())
        TouchReferencePlayer(paper(), area).play(area.fit(scribble), onFrame = null) {}
        // The robot first says every sufficiently good match it has, then the paper stays quiet for five seconds.
        awaitState(STUCK_MS) { it.attempt?.isHelpShown == true || it.attempt?.isGuessed == true }
        assertFalse("A scribble must not pass as a rabbit", journey.state.value.attempt?.isGuessed == true)
        awaitTag("journey_help_bubble")
        val bubble = bounds("journey_help_bubble")
        assertFalse("The bubble covers the drawing", bubble.overlaps(area.inkBounds(journey.document.snapshot())))
        val strokes = journey.document.snapshot().strokes.size
        compose.onNodeWithTag("journey_help_use").assertIsEnabled().performClick()
        awaitTag("journey_preview")
        tap("journey_place_it")
        awaitState { place.id in it.progress.placed }
        val placed = savedJourney().placed.getValue(place.id)
        assertEquals(PlacementOutcome.Chosen, placed.outcome)
        assertEquals(0, placed.stars)
        assertEquals(strokes, placed.strokes.size)
    }

    @Test
    fun unfinishedDrawingStays() {
        openFarm()
        val place = CampaignRoute.farm.places[1]
        openPaper(place)
        val area = DrawingTraceArea.read(paper())
        TouchReferencePlayer(paper(), area).play(area.fit(scribble), onFrame = null) {}
        val drawn = shape(journey.document.snapshot())
        compose.activityRule.scenario.recreate()
        awaitTag("drawing_canvas")
        assertEquals(drawn, shape(journey.document.snapshot()))
        pressBack()
        awaitTag("journey_scene")
        assertEquals(drawn, savedJourney().unfinished.getValue(place.id).strokes.map { it.points.size })
        // Back in the picture, the sketch shows at its place instead of the gap.
        val started = hasStateDescription(compose.activity.getString(R.string.campaign_place_started))
        compose.onNodeWithTag("journey_place_${place.id}").assert(started)
        openPaper(place)
        assertEquals(drawn, shape(journey.document.snapshot()))
        compose.activityRule.scenario.moveToState(Lifecycle.State.CREATED)
        assertNotNull(savedJourney().unfinished[place.id])
        compose.activityRule.scenario.moveToState(Lifecycle.State.RESUMED)
        tap("journey_undo")
        compose.runOnIdle { assertEquals(drawn.dropLast(1), shape(journey.document.snapshot())) }
    }

    @Test
    fun redrawKeepsTheOldPicture() {
        openFarm()
        val place = CampaignRoute.farm.places.first()
        trace(place)
        acceptDrawing()
        tap("journey_place_it")
        awaitState { place.id in it.progress.placed && it.screen is CampaignScreen.Scene }
        val first = savedJourney().placed.getValue(place.id)
        tap("journey_prompt_${place.id}")
        tap("journey_draw_again")
        awaitTag("drawing_canvas")
        compose.runOnIdle { assertTrue(journey.document.isEmpty) }
        pressBack()
        awaitTag("journey_scene")
        assertEquals(first, savedJourney().placed.getValue(place.id))
    }

    @Test
    fun otherModesStayUntouched() {
        compose.waitUntil(ENGINE_MS) { !game.state.value.isLoading }
        val settings = game.state.value.run { Triple(format, gameMode, selectedModel) }
        val collection = DrawingCollectionRepository(compose.activity)
        val place = CampaignRoute.farm.places.first()
        val collected = runBlocking { collection.loadPicture(place.promptId) }
        openFarm()
        trace(place)
        acceptDrawing()
        tap("journey_place_it")
        awaitState { place.id in it.progress.placed && it.screen is CampaignScreen.Scene }
        val after = runBlocking { collection.loadPicture(place.promptId) }
        if (collected == null) assertNull(after) else assertTrue(collected.sameAs(after))
        pressBack()
        awaitTag("journey_map")
        pressBack()
        awaitTag("play")
        assertEquals(AppRoute.Home, game.state.value.route)
        assertEquals(settings, game.state.value.run { Triple(format, gameMode, selectedModel) })
        assertTrue(game.state.value.roundResults.isEmpty())
        // The regular game still owns a working engine and its own paper.
        compose.runOnIdle { game.playAgain(listOf("")) }
        compose.waitUntil(ENGINE_MS) { game.state.value.isRoundStartEnabled }
        tap("start_round")
        compose.awaitDrawingPrompt()
        LocalReferenceTrace.draw(game, game.state.value.target) {}
        compose.waitUntil(GUESS_MS) { game.state.value.guessHistory.isNotEmpty() }
    }

    private fun leaveCelebration() {
        tap("journey_keep_here")
        awaitGone("journey_celebration")
    }

    private fun openFarm() {
        compose.waitUntil(ENGINE_MS) { !game.state.value.isLoading }
        tap("journey_open")
        awaitTag("journey_map")
        tap("journey_stop_farm")
        awaitTag("journey_scene")
        awaitState { it.isLoaded && it.engine == CampaignEngine.Ready }
    }

    private fun openPaper(place: CampaignPlace) {
        tap("journey_prompt_${place.id}")
        awaitTag("drawing_canvas")
        awaitState { it.attempt?.isPaperOpen == true }
    }

    private fun trace(place: CampaignPlace) {
        openPaper(place)
        assertTrue(LocalReferenceTrace.draw(paper(), place.promptId) {} > 0)
    }

    // Goes to the preview as a player would: after the robot's guess, or with the player's own drawing.
    private fun acceptDrawing() {
        awaitState(STUCK_MS) { it.attempt?.isGuessed == true || it.attempt?.isHelpShown == true }
        if (journey.state.value.attempt?.isGuessed == true) tap("journey_see_scene") else tap("journey_help_use")
        awaitTag("journey_preview")
    }

    private fun paper() = journey.tracedPaper(game.config.brushWidth)

    private fun shape(drawing: DrawingSnapshot) = drawing.strokes.map { it.points.size }

    private fun savedJourney() = checkNotNull(runBlocking { CampaignRepository(compose.activity).load() }.progress)

    private fun bounds(tag: String): Rect = compose.onNodeWithTag(tag).fetchSemanticsNode().boundsInRoot

    private fun tap(tag: String) {
        awaitTag(tag)
        compose.tapDialogButton(hasTestTag(tag))
        compose.waitForIdle()
    }

    private fun awaitTag(tag: String) =
        compose.waitUntil(SCREEN_MS) {
            compose.onAllNodes(hasTestTag(tag)).fetchSemanticsNodes(atLeastOneRootRequired = false).isNotEmpty()
        }

    private fun awaitGone(tag: String) =
        compose.waitUntil(SCREEN_MS) {
            compose.onAllNodes(hasTestTag(tag)).fetchSemanticsNodes(atLeastOneRootRequired = false).isEmpty()
        }

    private fun awaitState(
        timeoutMs: Long = SCREEN_MS,
        isReached: (CampaignUiState) -> Boolean,
    ) = compose.waitUntil(timeoutMs) { isReached(journey.state.value) }

    private companion object {
        const val ENGINE_MS = 60_000L
        const val SCREEN_MS = 15_000L
        const val GUESS_MS = 60_000L

        // Several wrong guesses three seconds apart and five quiet seconds.
        const val STUCK_MS = 120_000L

        // A zigzag and a short line, unlike any animal.
        val scribble =
            DrawingSnapshot(
                strokes =
                    listOf(
                            listOf(0f to 0f, 60f to 300f, 120f to 20f, 180f to 320f, 240f to 10f, 300f to 280f),
                            listOf(40f to 380f, 280f to 400f),
                        )
                        .map { line ->
                            Stroke(line.map { (x, y) -> StrokePoint(x = x, y = y, timestampMs = 0) }, width = 24f)
                        },
                revision = 0,
                editEpoch = 0,
            )
    }
}
