/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import androidx.lifecycle.ViewModelProvider
import de.koehlerspeyer.games.kritzelguess.drawing.DrawingDocument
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
        rubsOutTheMiddle(eraser = "eraser", undo = hasText(compose.activity.getString(R.string.undo))) { game.document }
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
        rubsOutTheMiddle(eraser = "journey_eraser", undo = hasTestTag("journey_undo")) { journey.document }
    }

    private fun rubsOutTheMiddle(eraser: String, undo: SemanticsMatcher, document: () -> DrawingDocument) {
        fun strokes() = compose.runOnIdle { document().snapshot().strokes.size }
        across(Offset(x = REACH, y = 0f))
        assertEquals(1, strokes())
        compose.onNodeWithTag(eraser).assertIsNotSelected().performClick()
        compose.onNodeWithTag(eraser).assertIsSelected()
        across(Offset(x = 0f, y = REACH))
        assertEquals("Both ends of the line stay", 2, strokes())
        compose.onNode(undo).assertIsEnabled().performClick()
        assertEquals(1, strokes())
        // Back to the pen, the same move draws a second line across the first.
        compose.onNodeWithTag(eraser).performClick()
        compose.onNodeWithTag(eraser).assertIsNotSelected()
        across(Offset(x = 0f, y = REACH))
        assertEquals(2, strokes())
        repeat(2) { compose.onNode(undo).performClick() }
        assertEquals(0, strokes())
    }

    private fun across(reach: Offset) {
        compose.onNodeWithTag("drawing_canvas").performTouchInput {
            swipe(start = center - reach, end = center + reach)
        }
    }

    private companion object {
        const val ENGINE_MS = 20_000L

        // Far enough for two clear ends and well inside the free paper.
        const val REACH = 140f
    }
}
