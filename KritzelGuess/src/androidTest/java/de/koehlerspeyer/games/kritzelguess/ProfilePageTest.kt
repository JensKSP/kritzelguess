/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess

import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.lifecycle.ViewModelProvider
import de.koehlerspeyer.games.kritzelguess.data.DoodleNames
import de.koehlerspeyer.games.kritzelguess.data.LabelCatalog
import de.koehlerspeyer.games.kritzelguess.data.PlayerStatsRepository
import de.koehlerspeyer.games.kritzelguess.game.AppRoute
import de.koehlerspeyer.games.kritzelguess.game.Badge
import de.koehlerspeyer.games.kritzelguess.game.GameFormat
import de.koehlerspeyer.games.kritzelguess.game.GameMode
import de.koehlerspeyer.games.kritzelguess.game.GameViewModel
import de.koehlerspeyer.games.kritzelguess.game.PlayMode
import de.koehlerspeyer.games.kritzelguess.game.PlayedGame
import de.koehlerspeyer.games.kritzelguess.game.PlayedRound
import de.koehlerspeyer.games.kritzelguess.game.PlayerStats
import de.koehlerspeyer.games.kritzelguess.game.StatsOutcome
import de.koehlerspeyer.games.kritzelguess.game.record
import de.koehlerspeyer.games.kritzelguess.ml.DrawingDifficulty
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Before
import org.junit.Rule
import org.junit.Test

/** Home opens Player 1's profile page, which shows the saved badges, statistics and drawings without changing them. */
class ProfilePageTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()

    private lateinit var previous: PlayerStats

    // One solo game: apple recognized after 4 s earns First Doodle and Lightning bronze, cat ran out of time.
    private val played =
        PlayerStats()
            .record(
                PlayedGame(
                    key = "profile-page-test",
                    mode = PlayMode.SOLO,
                    format = GameFormat.POINTS_CHALLENGE,
                    gameMode = GameMode.EASY,
                    rounds =
                        listOf(round("apple", StatsOutcome.RECOGNIZED, 4_000), round("cat", StatsOutcome.TIMED_OUT)),
                    isFinished = true,
                    score = 900,
                ),
            )

    private fun repository() = PlayerStatsRepository(compose.activity)

    private fun viewModel() = ViewModelProvider(compose.activity)[GameViewModel::class.java]

    private fun text(id: Int, vararg args: Any) = compose.activity.getString(id, *args)

    @Before
    fun seedStatistics() {
        previous = repository().load()
        compose.runOnIdle { repository().save(played) }
        compose.waitUntil(LOAD_TIMEOUT_MS) { !viewModel().state.value.isLoading }
    }

    @After
    fun restoreStatistics() {
        compose.runOnIdle {
            viewModel().home()
            repository().save(previous)
        }
    }

    @Test
    fun newBadgesStayNewWhenSeen() {
        compose.waitUntil(LOAD_TIMEOUT_MS) { exists("new_badges_dot") }
        compose.onNodeWithTag("profile_button").performClick()
        compose.onNodeWithTag("profile_page").assertIsDisplayed()
        compose
            .onNodeWithTag("profile_badge_count")
            .assertTextContains(text(R.string.profile_badge_count, 2, Badge.entries.size))
        compose.onNodeWithTag(testTag = "hat_pin_first_doodle", useUnmergedTree = true).assertExists()
        compose.onNodeWithTag(testTag = "hat_pin_lightning", useUnmergedTree = true).assertExists()
        compose.onNodeWithTag(testTag = "hat_pin_regular", useUnmergedTree = true).assertDoesNotExist()
        // Each pin opens its details.
        showBadge(
            "first_doodle",
            text(R.string.badge_first_doodle),
            text(R.string.badge_new),
            text(R.string.badge_earned),
        )
        showBadge(
            "lightning",
            text(R.string.badge_lightning),
            text(R.string.badge_bronze),
            text(R.string.badge_progress, 1, 10),
        )
        showBadge("comeback", text(R.string.badge_secret), text(R.string.badge_secret_rule))
        compose.tapPageBack()
        compose.waitUntil(LOAD_TIMEOUT_MS) { viewModel().state.value.route == AppRoute.Home }
        // Only the ceremony marks badges as seen; looking at them keeps the dot.
        compose.onNodeWithTag(testTag = "new_badges_dot", useUnmergedTree = true).assertExists()
        assertEquals(played.unseen, repository().load().unseen)
    }

    @Test
    fun statisticsFollowTheFilters() {
        compose.onNodeWithTag("profile_button").performClick()
        compose.openProfileTab("statistics")
        compose.scrollToOnTab("stat_games").assertTextContains("1")
        compose.onNodeWithTag("stat_rounds").assertTextContains("2")
        compose.scrollToOnTab("stat_timed_out").assertTextContains("1")
        compose.scrollToOnTab("stats_times")
        compose.onNodeWithTag("stat_wins").assertExists()
        chooseFilter(filter = "stats_mode", choice = "solo")
        compose.onNodeWithTag("stats_filter_summary").assertTextContains(text(R.string.stats_solo))
        compose.onNodeWithTag("stat_wins").assertDoesNotExist()
        compose.onNodeWithTag("stat_perfect").assertExists()
        chooseFilter(filter = "stats_mode", choice = "multiplayer")
        compose.onNodeWithTag("stats_empty").assertExists()
        chooseFilter(filter = "stats_mode", choice = "all")
        compose.onNodeWithTag("stats_filter_summary").assertDoesNotExist()
        chooseFilter(filter = "stats_difficulty", choice = "hard")
        compose.onNodeWithTag("stats_empty").assertExists()
    }

    // The filters wait in a dialog behind one chip; a choice applies at once.
    private fun chooseFilter(filter: String, choice: String) {
        compose.scrollToOnTab("stats_filters").performClick()
        compose.onNodeWithTag("${filter}_$choice").performScrollTo().performClick()
        compose.tapDialogButton(hasTestTag("stats_filters_close"))
        compose.waitForIdle()
    }

    // Opens a badge's details from its pin, checks the texts and closes them again.
    private fun showBadge(badge: String, vararg texts: String) {
        compose.scrollToOnTab("badge_$badge").performClick()
        texts.forEach { compose.onNode(hasText(it) and isDialogText()).assertExists() }
        compose.tapDialogButton(hasText(text(R.string.close)))
        compose.onNodeWithTag("badge_detail").assertDoesNotExist()
    }

    private fun isDialogText() = hasAnyAncestor(isDialog())

    @Test
    fun collectionPreviewsEveryPrompt() {
        val names = DoodleNames(compose.activity)
        compose.onNodeWithTag("profile_button").performClick()
        compose.openProfileTab("drawings")
        compose.scrollToOnTab("collection_easy").assertTextContains(text(R.string.badge_progress, 1, 150))
        compose.scrollToOnTab("drawings_button").performClick()
        compose.waitUntil(LOAD_TIMEOUT_MS) { exists("drawing_apple") }
        compose
            .onNodeWithTag("drawing_apple")
            .assertTextContains(names.displayName("apple"))
            .assert(hasContentDescription(text(R.string.drawings_recognized_description, 1)))
        compose.onNodeWithTag("collection_grid").performScrollToNode(hasTestTag("drawing_cat"))
        compose.onNodeWithTag("drawing_cat").assertTextContains(text(R.string.drawings_missed)).performClick()
        compose.waitUntil(LOAD_TIMEOUT_MS) { exists("preview_sample_picture") }
        compose.onNodeWithTag("preview_mine").assertDoesNotExist()
        compose.onNodeWithTag("preview_example").assertDoesNotExist()
        compose.tapDialogButton(hasTestTag("preview_close"))
        compose.onNodeWithTag("collection_grid").performScrollToNode(hasTestTag("drawing_sun"))
        compose.waitUntil(LOAD_TIMEOUT_MS) { exists("example_sun") }
        compose
            .onNodeWithTag("drawing_sun")
            .assert(hasContentDescription(names.displayName("sun")))
            .assertTextContains(text(R.string.drawings_not_drawn))
            .performClick()
        compose.waitUntil(LOAD_TIMEOUT_MS) { exists("preview_sample_picture") }
        compose.onNodeWithTag("practice_start").assertExists()
        compose.tapDialogButton(hasTestTag("preview_close"))
        // The filters scroll away on short screens. A new difficulty starts at the top.
        compose.onNodeWithTag("collection_tab_hard").performScrollTo().performClick()
        val firstHard = catalog(DrawingDifficulty.HARD).first()
        compose.waitUntil(LOAD_TIMEOUT_MS) { exists("drawing_$firstHard") }
        compose.onNodeWithTag("drawing_$firstHard").assertIsDisplayed()
        assertFalse(exists("drawing_apple"))
    }

    @Test
    fun collectionSearchAndWins() {
        val names = DoodleNames(compose.activity)
        openCollection()
        compose.waitUntil(LOAD_TIMEOUT_MS) { exists("drawing_apple") }
        val search = compose.onNodeWithTag("collection_search")
        val wins = compose.onNodeWithTag("collection_won_only")
        compose.onNodeWithTag("collection_tab_all").assertIsSelected()
        compose.onNodeWithTag("collection_grid").performScrollToIndex(SCROLLED_TILE)
        wins.performScrollTo().assertIsNotSelected().performClick().assertIsSelected()
        compose.onNodeWithTag("drawing_apple").assertIsDisplayed()
        compose.onNodeWithTag("drawing_cat").assertDoesNotExist()
        compose.onNodeWithTag("drawing_sun").assertDoesNotExist()
        search.performClick().performTextInput(names.displayName("cat").take(1))
        search.assertIsFocused().performTextInput(names.displayName("cat").drop(1))
        compose.onNodeWithTag("collection_empty").assertExists()
        search.assertIsFocused().performTextReplacement(names.displayName("apple").uppercase())
        search.assertIsFocused().performImeAction()
        compose.onNodeWithTag("drawing_apple").assertIsDisplayed().performClick()
        compose.tapDialogButton(hasTestTag("preview_close"))
        wins.assertIsSelected()
        compose.onNodeWithTag("collection_tab_medium").performClick()
        compose.onNodeWithTag("collection_empty").assertIsDisplayed()
        compose.activityRule.scenario.recreate()
        compose.waitUntil(LOAD_TIMEOUT_MS) { exists("collection_empty") }
        wins.assertIsSelected()
        search.assertTextContains(names.displayName("apple").uppercase())
        compose.onNodeWithTag("collection_tab_medium").assertIsSelected()
        compose.onNodeWithTag("collection_clear").performClick()
        compose.onNodeWithTag("collection_empty").assertExists()
        wins.performClick().assertIsNotSelected()
        compose.onNodeWithTag("drawing_cow").assertIsDisplayed()
        compose.onNodeWithTag("collection_tab_all").performClick()
        search.performClick().performTextReplacement(names.displayName("castle"))
        search.performImeAction()
        compose.onNodeWithTag("drawing_castle").assertIsDisplayed()
        compose.onNodeWithTag("drawing_sun").assertDoesNotExist()
        compose.onNodeWithTag("collection_clear").performClick()
        compose.onNodeWithTag("drawing_sun").assertIsDisplayed()
    }

    @Test
    fun collectionKeepsScrollPosition() {
        val all = DrawingDifficulty.entries.flatMap(::catalog)
        openCollection()
        compose.waitUntil(LOAD_TIMEOUT_MS) { exists("drawing_${all.first()}") }
        val grid = compose.onNodeWithTag("collection_grid")
        grid.performScrollToIndex(all.lastIndex).performScrollTo()
        val visibleHeight = grid.fetchSemanticsNode().boundsInRoot.height
        val last = "drawing_${all.last()}"
        compose.onNodeWithTag(last).assertIsDisplayed()
        // The filters must be measured before the grid restores the last row.
        compose.activityRule.scenario.recreate()
        // In a short window the filters scroll above the grid. Restore that offset as well.
        compose.waitUntil(LOAD_TIMEOUT_MS) {
            isDisplayed(last) && grid.fetchSemanticsNode().boundsInRoot.height == visibleHeight
        }
        assertFalse(exists("drawing_${all.first()}"))
    }

    private fun openCollection() {
        compose.onNodeWithTag("profile_button").performClick()
        compose.openProfileTab("drawings")
        compose.scrollToOnTab("drawings_button").performClick()
    }

    private fun isDisplayed(tag: String) = runCatching { compose.onNodeWithTag(tag).assertIsDisplayed() }.isSuccess

    private fun catalog(difficulty: DrawingDifficulty): List<String> {
        val assets = compose.activity.assets
        val text = assets.open("ml/${difficulty.name.lowercase()}.txt").bufferedReader().use { it.readText() }
        return LabelCatalog.parse(text).ids
    }

    // The dot and the pins sit inside merged nodes: the profile button and the hat.
    private fun exists(tag: String) =
        compose.onAllNodes(hasTestTag(tag), useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()

    private fun round(target: String, outcome: StatsOutcome, elapsedMs: Long = DURATION_MS) =
        PlayedRound(
            targetId = target,
            difficulty = DrawingDifficulty.EASY,
            outcome = outcome,
            elapsedMs = elapsedMs,
            timeLimitMs = DURATION_MS,
        )

    private companion object {
        const val LOAD_TIMEOUT_MS = 10_000L
        const val SCROLLED_TILE = 120
        val DURATION_MS = DrawingDifficulty.EASY.defaultRoundDurationMs
    }
}
