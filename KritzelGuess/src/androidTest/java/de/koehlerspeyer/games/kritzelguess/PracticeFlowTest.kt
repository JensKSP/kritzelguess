/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasAnySibling
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.lifecycle.ViewModelProvider
import androidx.test.espresso.Espresso.pressBack
import de.koehlerspeyer.games.kritzelguess.data.DoodleNames
import de.koehlerspeyer.games.kritzelguess.data.DrawingCollectionRepository
import de.koehlerspeyer.games.kritzelguess.data.PlayerStatsRepository
import de.koehlerspeyer.games.kritzelguess.game.GamePhase
import de.koehlerspeyer.games.kritzelguess.game.GameViewModel
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class PracticeFlowTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()

    @Test
    fun practiceFromCollection() {
        val game = ViewModelProvider(compose.activity)[GameViewModel::class.java]
        val stats = PlayerStatsRepository(compose.activity)
        val before = stats.load()
        val pictures = DrawingCollectionRepository(compose.activity)
        val saved = runBlocking { pictures.loadPicture("cat") }
        val name = DoodleNames(compose.activity).displayName("cat")
        compose.waitUntil(15_000) { !game.state.value.isLoading }
        assertFalse(game.state.value.isDemo)
        openPractice(name)
        compose.onNodeWithTag("target").assertTextContains(name)
        compose.onNodeWithTag("fullscreen_time").assertDoesNotExist()
        compose.onNodeWithTag("fullscreen_points").assertDoesNotExist()
        compose.awaitDrawingPrompt()
        assertTrue(LocalReferenceTrace.draw(game, "cat") {} > 0)
        compose.waitUntil(30_000) { game.state.value.phase == GamePhase.Recognized }
        assertTrue(game.state.value.roundResults.isEmpty())
        // The tools that it replaces stay unplaced in the tree and have a robot of their own.
        val besideTheResult = hasAnyAncestor(hasTestTag("robot") and hasAnySibling(hasTestTag("practice_again")))
        compose
            .onNode(hasTestTag("robot_line") and besideTheResult)
            .assertTextContains(compose.activity.getString(R.string.campaign_guessed, name))
        compose.onNodeWithTag("practice_again").performScrollTo().performClick()
        compose.runOnIdle {
            assertTrue(game.document.isEmpty)
            assertTrue(game.state.value.guessHistory.isEmpty())
        }
        compose.activityRule.scenario.recreate()
        compose.onNodeWithTag("target").assertTextContains(name)
        pressBack()
        awaitTag("collection_preview")
        compose.tapDialogButton(hasTestTag("practice_start"))
        compose.onNodeWithTag("practice_back").performClick()
        awaitTag("collection_preview")
        compose.tapDialogButton(hasTestTag("preview_close"))
        compose.onNodeWithTag("collection_search").assertTextContains(name)
        compose.onNodeWithTag("drawing_cat").assertIsDisplayed()
        assertEquals(before, stats.load())
        val after = runBlocking { pictures.loadPicture("cat") }
        assertTrue(if (saved == null) after == null else after != null && saved.sameAs(after))
        saved?.recycle()
        after?.recycle()
    }

    private fun openPractice(name: String) {
        compose.onNodeWithTag("profile_button").performClick()
        compose.openProfileTab("drawings")
        compose.scrollToOnTab("drawings_button").performClick()
        awaitTag("collection_search")
        val search = compose.onNodeWithTag("collection_search")
        search.performClick().performTextReplacement(name)
        search.performImeAction()
        awaitTag("drawing_cat")
        compose.onNodeWithTag("drawing_cat").performScrollTo().performClick()
        awaitTag("collection_preview")
        compose.tapDialogButton(hasTestTag("practice_start"))
        awaitTag("drawing_canvas")
    }

    private fun awaitTag(tag: String) {
        compose.waitUntil(10_000) {
            compose.onAllNodesWithTag(tag).fetchSemanticsNodes(atLeastOneRootRequired = false).isNotEmpty()
        }
    }
}
