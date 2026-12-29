/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import androidx.lifecycle.ViewModelProvider
import de.koehlerspeyer.games.kritzelguess.drawing.ERASER_RADIUS
import de.koehlerspeyer.games.kritzelguess.game.GameViewModel
import de.koehlerspeyer.games.kritzelguess.game.campaign.CampaignRoute
import de.koehlerspeyer.games.kritzelguess.game.campaign.CampaignViewModel
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.RuleChain

/** The eraser with real touch input on the paper of the quick game and of the journey. */
class EraserFlowTest {
    private val compose = createAndroidComposeRule<MainActivity>()

    @get:Rule val rules: RuleChain = RuleChain.outerRule(EmptyJourney()).around(compose)

    private val game
        get() = ViewModelProvider(compose.activity)[GameViewModel::class.java]

    @Test
    fun quickGameRubsOutALine() {
        compose.waitUntil(ENGINE_MS) { !game.state.value.isLoading }
        compose.playAlone()
        compose.onNodeWithTag("start_round").performClick()
        compose.waitUntil(ENGINE_MS) { game.state.value.isDrawingEnabled }
        compose.awaitDrawingPrompt()
        val undo = hasText(compose.activity.getString(R.string.undo))
        rubsOutTheMiddle(eraser = "eraser", undo = undo, paper = game.tracedPaper())
    }

    @Test
    fun journeyRubsOutALine() {
        compose.waitUntil(ENGINE_MS) { !game.state.value.isLoading }
        val prompt = "journey_place_${CampaignRoute.farm.places.first().id}"
        listOf("play", "journey_stop_farm", prompt, "journey_start").forEach { tag ->
            compose.waitUntil(ENGINE_MS) { compose.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty() }
            compose.waitUntil(ENGINE_MS) { runCatching { compose.onNodeWithTag(tag).assertIsEnabled() }.isSuccess }
            compose.onNodeWithTag(tag).performClick()
        }
        val journey = ViewModelProvider(compose.activity)[CampaignViewModel::class.java]
        val paper = journey.tracedPaper(game.config.brushWidth)
        rubsOutTheMiddle(eraser = "journey_eraser", undo = hasTestTag("journey_undo"), paper = paper)
    }

    private fun rubsOutTheMiddle(eraser: String, undo: SemanticsMatcher, paper: TracedPaper) {
        fun strokes() = compose.runOnIdle { paper.document.snapshot().strokes.size }
        // The eraser is wider than the brush, and both keep clear of the panels.
        val area = DrawingTraceArea.read(paper)
        val free = area.safe.inflate(-ERASER_RADIUS * area.viewport.scale).translate(-area.canvas.topLeft)
        val line = free.centerLeft to free.centerRight
        val rub = free.topCenter to free.bottomCenter
        swipe(line)
        assertEquals(1, strokes())
        useTool(hasTestTag(eraser)) { assertIsNotSelected().performClick() }
        useTool(hasTestTag(eraser)) { assertIsSelected() }
        swipe(rub)
        assertEquals("Both ends of the line stay", 2, strokes())
        useTool(undo) { assertIsEnabled().performClick() }
        assertEquals(1, strokes())
        // Back to the pen, the same move draws a second line across the first.
        useTool(hasTestTag(eraser)) { performClick() }
        useTool(hasTestTag(eraser)) { assertIsNotSelected() }
        swipe(rub)
        assertEquals(2, strokes())
        repeat(2) { useTool(undo) { performClick() } }
        assertEquals(0, strokes())
    }

    // On a slow device the robot may offer its help, which takes the place of the journey's tools. That can also happen
    // between finding a tool and using it. Declined help stays away until the drawing changes, so one retry is enough.
    private fun useTool(matcher: SemanticsMatcher, use: SemanticsNodeInteraction.() -> Unit) {
        declineHelp()
        try {
            compose.onNode(matcher).use()
        } catch (covered: AssertionError) {
            if (!declineHelp()) throw covered
            compose.onNode(matcher).use()
        }
    }

    private fun declineHelp(): Boolean {
        val keepDrawing = compose.onAllNodesWithTag("journey_help_keep")
        val isHelpShown = keepDrawing.fetchSemanticsNodes().isNotEmpty()
        if (isHelpShown) keepDrawing.onFirst().performClick()
        return isHelpShown
    }

    private fun swipe(way: Pair<Offset, Offset>) {
        compose.onNodeWithTag("drawing_canvas").performTouchInput { swipe(start = way.first, end = way.second) }
    }

    private companion object {
        const val ENGINE_MS = 20_000L
    }
}
