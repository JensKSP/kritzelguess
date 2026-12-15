/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess

import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.lifecycle.ViewModelProvider
import de.koehlerspeyer.games.kritzelguess.data.DrawingCollectionRepository
import de.koehlerspeyer.games.kritzelguess.data.PlayerStatsRepository
import de.koehlerspeyer.games.kritzelguess.drawing.DrawingBitmapRenderer
import de.koehlerspeyer.games.kritzelguess.drawing.DrawingSnapshot
import de.koehlerspeyer.games.kritzelguess.game.GameMode
import de.koehlerspeyer.games.kritzelguess.game.GamePhase
import de.koehlerspeyer.games.kritzelguess.game.GameViewModel
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test

class DrawingCollectionFlowTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()

    @Test
    fun compareWinningDrawing() {
        assumeTrue("The drawing replacement test needs isolated storage", compose.activity.packageName.endsWith(".qa"))
        val collection = DrawingCollectionRepository(compose.activity)
        val (id, drawing) = drawRound()
        runBlocking { checkSavedPicture(collection, id, drawing) }
        // Return to the ordinary activity and its own ViewModel for the profile and recreation checks.
        compose.activityRule.scenario.recreate()

        compose.onNodeWithTag("profile_button").performScrollTo().performClick()
        compose.openProfileTab("drawings")
        compose.scrollToOnTab("drawings_button").performClick()
        awaitTag("drawing_sun")
        compose.onNodeWithTag("collection_grid").performScrollToNode(hasTestTag("drawing_$id"))
        awaitTag("ink_$id")
        compose.onNodeWithTag("preview_example").assertDoesNotExist()
        compose.onNodeWithTag("drawing_$id").performClick()
        awaitTag("preview_own_picture")
        compose.onNodeWithTag("preview_mine").assertIsSelected()
        compose.onNodeWithTag("preview_example").performClick().assertIsSelected()
        awaitTag("preview_sample_picture")
        compose.activityRule.scenario.recreate()
        awaitTag("preview_sample_picture")
        compose.onNodeWithTag("preview_example").assertIsSelected()
        compose.tapDialogButton(hasTestTag("preview_close"))
        awaitTag("ink_$id")
        compose.onNodeWithTag("drawing_$id").assertIsDisplayed().performClick()
        awaitTag("preview_own_picture")
        compose.onNodeWithTag("preview_mine").assertIsSelected()
        compose.onNodeWithTag("preview_example").performClick()
        compose.onNodeWithTag("preview_mine").performClick()
        awaitTag("preview_own_picture")
        verifyOpenPreviewRefresh(id, drawing)
    }

    private fun verifyOpenPreviewRefresh(id: String, drawing: DrawingSnapshot) {
        val picture = compose.onNodeWithTag("preview_own_picture", useUnmergedTree = true)
        val before = picture.captureToImage().asAndroidBitmap()
        // Simulate the same prompt being won again in another window while this preview is still open.
        val repository = PlayerStatsRepository(compose.activity)
        val previous = repository.load()
        val tally = previous.drawings.getValue(id)
        val win = tally.copy(drawn = tally.drawn + 1, recognized = tally.recognized + 1)
        val collection = DrawingCollectionRepository(compose.activity)
        val firstStroke = drawing.strokes.first()
        val dot = drawing.copy(strokes = listOf(firstStroke.copy(points = firstStroke.points.take(1))))
        runBlocking { collection.record(id, dot) }
        compose.runOnIdle { repository.save(previous.copy(drawings = previous.drawings + (id to win))) }
        compose.waitUntil(10_000) {
            val after = picture.captureToImage().asAndroidBitmap()
            val hasChanged = !after.sameAs(before)
            after.recycle()
            hasChanged
        }
        before.recycle()
    }

    private suspend fun checkSavedPicture(
        collection: DrawingCollectionRepository,
        id: String,
        drawing: DrawingSnapshot,
    ) {
        val expected = DrawingBitmapRenderer.render(drawing)
        val stored = checkNotNull(collection.loadPicture(id))
        assertTrue(stored.sameAs(expected))
        stored.recycle()
        val firstStroke = drawing.strokes.first()
        val dot = drawing.copy(strokes = listOf(firstStroke.copy(points = firstStroke.points.take(1))))
        collection.record(id, dot)
        val replacement = checkNotNull(collection.loadPicture(id))
        assertFalse(replacement.sameAs(expected))
        replacement.recycle()
        collection.record(id, drawing)
        collection.record(id, drawing.copy(strokes = emptyList()))
        val retained = checkNotNull(collection.loadPicture(id))
        assertTrue(retained.sameAs(expected))
        retained.recycle()
        expected.recycle()
    }

    private fun drawRound(): Pair<String, DrawingSnapshot> {
        val activity = compose.activity
        val game = compose.runOnIdle {
            val stock = ViewModelProvider(activity)[GameViewModel::class.java]
            stock.home()
            // The real model recognizes this Easy reference well inside one round on the CI emulator.
            val config = stock.config.copy(targetAllowlist = setOf("cat"))
            val factory = AppContainer(activity.applicationContext, config).viewModelFactory
            ViewModelProvider(activity, factory)["collection", GameViewModel::class.java]
        }
        activity.useTestAgeChecker(game)
        compose.runOnIdle { game.setGameMode(GameMode.EASY) }
        compose.waitUntil(15_000) { !game.state.value.isLoading }
        compose.runOnIdle { game.playAgain() }
        compose.waitUntil(15_000) { game.state.value.isRoundStartEnabled }
        assertFalse(game.state.value.isDemo)
        compose.onNodeWithTag("start_round").performClick()
        compose.awaitDrawingPrompt()
        val id = game.state.value.target
        assertTrue(LocalReferenceTrace.draw(game, id) {} > 0)
        compose.waitUntil(game.state.value.roundDurationMs) { game.state.value.isTerminal }
        assertEquals(GamePhase.Recognized, game.state.value.phase)
        return compose.runOnIdle {
            val drawing = game.document.snapshot()
            game.home()
            id to drawing
        }
    }

    private fun awaitTag(tag: String) {
        compose.waitUntil(10_000) {
            compose
                .onAllNodesWithTag(tag, useUnmergedTree = true)
                .fetchSemanticsNodes(atLeastOneRootRequired = false)
                .isNotEmpty()
        }
    }
}
