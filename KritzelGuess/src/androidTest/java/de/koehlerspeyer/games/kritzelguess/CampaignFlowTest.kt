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
import androidx.compose.ui.test.assertIsSelected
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
import de.koehlerspeyer.games.kritzelguess.data.PlayerStatsRepository
import de.koehlerspeyer.games.kritzelguess.drawing.DrawingSnapshot
import de.koehlerspeyer.games.kritzelguess.drawing.Stroke
import de.koehlerspeyer.games.kritzelguess.drawing.StrokePoint
import de.koehlerspeyer.games.kritzelguess.game.AppRoute
import de.koehlerspeyer.games.kritzelguess.game.GameViewModel
import de.koehlerspeyer.games.kritzelguess.game.campaign.CampaignEngine
import de.koehlerspeyer.games.kritzelguess.game.campaign.CampaignPlace
import de.koehlerspeyer.games.kritzelguess.game.campaign.CampaignProgress
import de.koehlerspeyer.games.kritzelguess.game.campaign.CampaignRoute
import de.koehlerspeyer.games.kritzelguess.game.campaign.CampaignScreen
import de.koehlerspeyer.games.kritzelguess.game.campaign.CampaignUiState
import de.koehlerspeyer.games.kritzelguess.game.campaign.CampaignViewModel
import de.koehlerspeyer.games.kritzelguess.game.campaign.PlacementOutcome
import de.koehlerspeyer.games.kritzelguess.game.campaign.atLevel
import de.koehlerspeyer.games.kritzelguess.game.campaign.picturesIn
import de.koehlerspeyer.games.kritzelguess.ml.DrawingDifficulty
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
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
        val places = CampaignRoute.farm.places
        places.forEachIndexed { index, place ->
            trace(place)
            acceptDrawing()
            awaitState { it.progress.placed[place.id] != null && it.screen is CampaignScreen.Scene }
            val (progress, celebration) = journey.state.value.run { progress to celebration }
            assertEquals(index + 1, progress.picturesIn(CampaignRoute.farm))
            // The last picture finishes the farm and opens the village.
            assertEquals(place == places.last(), celebration != null)
            assertEquals(place == places.last(), "village" in progress.openedStops)
        }
        // The last picture lands first.
        awaitTag("journey_celebration")
        tap("journey_keep_here")
        awaitGone("journey_celebration")
        val before = journey.state.value.progress
        val outcomes = before.placed.mapValues { it.value.outcome }
        Log.i("KritzelGuess", "Farm outcomes: $outcomes")
        // Only a drawing that the robot knew earns its star.
        before.placed.forEach { (id, drawing) ->
            assertEquals("$id: $drawing", drawing.outcome == PlacementOutcome.Guessed, drawing.stars > 0)
        }
        assertTrue("The robot never guessed a drawing: $outcomes", PlacementOutcome.Guessed in outcomes.values)
        assertEquals(before.placed, savedJourney().placed)
        compose.activityRule.scenario.recreate()
        compose.onNodeWithTag("journey_scene").assertIsDisplayed()
        assertEquals(before.placed, journey.state.value.progress.placed)
    }

    @Test
    fun useMyDrawingWhenStuck() {
        openFarm()
        val place = CampaignRoute.farm.places.first()
        tap("journey_place_${place.id}")
        awaitTag("journey_level_1")
        tap("journey_level_1")
        tap("journey_start")
        awaitState { it.attempt?.isPaperOpen == true }
        tap("journey_example_tile")
        awaitTag("journey_example")
        pressBack()
        awaitGone("journey_example")
        val area = DrawingTraceArea.read(paper())
        TouchReferencePlayer(paper(), area).play(area.fit(scribble), onFrame = null) {}
        // The robot quickly says every sufficiently good match it has and then offers its choices.
        tap("journey_done")
        awaitState(STUCK_MS) { it.attempt?.isHelpShown == true || it.attempt?.isGuessed == true }
        assertFalse("A scribble must not pass as a carrot", journey.state.value.attempt?.isGuessed == true)
        awaitTag("journey_help_bubble")
        val bubble = bounds("journey_help_bubble")
        assertFalse("The bubble covers the drawing", bubble.overlaps(area.inkBounds(journey.document.snapshot())))
        val strokes = journey.document.snapshot().strokes.size
        compose.onNodeWithTag("journey_help_use").assertIsEnabled().performClick()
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
        awaitState { place.id in it.progress.placed && it.screen is CampaignScreen.Scene }
        val first = savedJourney().placed.getValue(place.id)
        tap("journey_place_${place.id}")
        tap("journey_draw_again")
        awaitTag("drawing_canvas")
        compose.runOnIdle { assertTrue(journey.document.isEmpty) }
        pressBack()
        awaitTag("journey_scene")
        assertEquals(first, savedJourney().placed.getValue(place.id))
    }

    @Test
    fun forestPlaysLikeTheFarm() {
        // The way to the forest is long, so the saved journey is already there.
        val start = CampaignProgress(openedStops = setOf("farm", "forest"))
        compose.activityRule.scenario.moveToState(Lifecycle.State.CREATED)
        assertNotNull(runBlocking { CampaignRepository(compose.activity).update { start } })
        compose.activityRule.scenario.moveToState(Lifecycle.State.RESUMED)
        openStop("forest")
        val snail = checkNotNull(CampaignRoute.stop("forest")).places[1]
        tap("journey_place_${snail.id}")
        compose.onNodeWithTag("journey_level_2").assertIsSelected()
        tap("journey_start")
        assertTrue(LocalReferenceTrace.draw(paper(), snail.promptId) {} > 0)
        acceptDrawing()
        awaitState { it.screen is CampaignScreen.Scene }
        val progress = savedJourney()
        assertEquals(setOf(snail.id), progress.placed.keys)
        val drawing = progress.placed.getValue(snail.id)
        assertEquals("The robot does not know the snail", PlacementOutcome.Guessed, drawing.outcome)
        // A slow device may have needed all the time for its guesses.
        assertTrue("$drawing", drawing.stars in 1..2)
    }

    @Test
    fun hardestDrawingEarnsThreeStars() {
        openFarm()
        val coop = CampaignRoute.farm.places[4]
        tap("journey_place_${coop.id}")
        awaitTag("journey_level_1")
        compose.onNodeWithTag("journey_level_2").assertIsSelected()
        tap("journey_level_3")
        awaitState { it.attempt?.run { place.promptId } == "turkey" }
        compose.onNodeWithTag("journey_level_3").assertIsSelected()
        tap("journey_level_1")
        awaitState { it.attempt?.run { place.promptId } == "worm" }
        compose.onNodeWithTag("fullscreen_time").assertDoesNotExist()
        pressBack()
        // Back in the picture, medium is still what the game proposes.
        val roof = CampaignRoute.farm.places[2].atLevel(DrawingDifficulty.HARD)
        tap("journey_place_${roof.id}")
        compose.onNodeWithTag("journey_level_2").assertIsSelected()
        tap("journey_level_3")
        awaitState { it.attempt?.place == roof }
        tap("journey_start")
        assertTrue(LocalReferenceTrace.draw(paper(), roof.promptId) {} > 0)
        acceptDrawing()
        awaitState { it.screen is CampaignScreen.Scene }
        val placed = savedJourney().placed.getValue(roof.id)
        assertEquals(roof.promptId, placed.promptId)
        assertEquals("$placed", if (placed.outcome == PlacementOutcome.Guessed) 3 else 0, placed.stars)
        assertEquals(DrawingDifficulty.HARD, savedJourney().level)
    }

    @Test
    fun hiddenLadderJoinsThePicture() {
        openFarm()
        val ladder = checkNotNull(CampaignRoute.farm.hidden)
        tap("journey_place_${ladder.id}")
        awaitTag("journey_start")
        compose.onNodeWithTag("journey_level_1").assertDoesNotExist()
        tap("journey_start")
        assertTrue(LocalReferenceTrace.draw(paper(), ladder.promptId) {} > 0)
        acceptDrawing()
        awaitState { it.screen is CampaignScreen.Scene }
        val saved = savedJourney()
        assertEquals("ladder", saved.placed.getValue(ladder.id).promptId)
        assertEquals("It is an extra", 0, saved.picturesIn(CampaignRoute.farm))
        assertEquals(DrawingDifficulty.MEDIUM, saved.level)
    }

    @Test
    fun picturesCountEverywhere() {
        compose.waitUntil(ENGINE_MS) { !game.state.value.isLoading }
        val settings = game.state.value.run { Triple(format, gameMode, selectedModel) }
        val collection = DrawingCollectionRepository(compose.activity)
        val statistics = PlayerStatsRepository(compose.activity)
        val place = CampaignRoute.farm.places.first()
        fun timesDrawn() = statistics.load().drawings[place.promptId]?.recognized ?: 0
        openFarm()
        val before = timesDrawn()
        trace(place)
        acceptDrawing()
        awaitState { place.id in it.progress.placed && it.screen is CampaignScreen.Scene }
        // The robot knew the drawing, so it counts like a round.
        assertEquals(PlacementOutcome.Guessed, savedJourney().placed.getValue(place.id).outcome)
        compose.waitUntil(SCREEN_MS) { timesDrawn() == before + 1 }
        compose.waitUntil(SCREEN_MS) { runBlocking { collection.loadPicture(place.promptId) } != null }
        pressBack()
        awaitTag("journey_map")
        pressBack()
        awaitTag("play_together")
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

    private fun openFarm() = openStop("farm")

    private fun openStop(id: String) {
        compose.waitUntil(ENGINE_MS) { !game.state.value.isLoading }
        tap("play")
        awaitTag("journey_map")
        tap("journey_stop_$id")
        awaitTag("journey_scene")
        awaitState { it.isLoaded && it.engine == CampaignEngine.Ready }
    }

    private fun openPaper(place: CampaignPlace) {
        tap("journey_place_${place.id}")
        awaitTag("drawing_canvas")
        awaitState { it.attempt?.isPaperOpen == true }
        // The card with the word waits on blank paper.
        if (journey.document.isEmpty) tap("journey_start")
    }

    private fun trace(place: CampaignPlace) {
        openPaper(place)
        assertTrue(LocalReferenceTrace.draw(paper(), place.promptId) {} > 0)
    }

    // Puts the drawing into the picture as a player would: after the robot's guess, or as it is.
    private fun acceptDrawing() {
        awaitAnswer()
        if (journey.state.value.attempt?.isTimeUpShown == true) {
            // A slow device may need the whole time for the guesses.
            tap("journey_time_keep")
            awaitAnswer()
        }
        if (journey.state.value.attempt?.isGuessed == true) {
            tap("journey_keep_drawing")
            tap("journey_place_it")
        } else {
            tap("journey_help_use")
        }
    }

    private fun awaitAnswer() =
        awaitState(STUCK_MS) { it.attempt?.run { isGuessed || isHelpShown || isTimeUpShown } == true }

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
