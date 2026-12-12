/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess

import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performScrollToNode
import androidx.lifecycle.ViewModelProvider
import de.koehlerspeyer.games.kritzelguess.data.DoodleNames
import de.koehlerspeyer.games.kritzelguess.data.LabelCatalog
import de.koehlerspeyer.games.kritzelguess.data.PlayerStatsRepository
import de.koehlerspeyer.games.kritzelguess.game.AppRoute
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
        compose.onNodeWithTag("profile_button").performScrollTo().performClick()
        compose.onNodeWithTag("profile_page").assertIsDisplayed()
        compose.onNodeWithTag("profile_badge_count").assertTextContains(text(R.string.profile_badge_count, 2, 24))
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
        compose.onNodeWithTag("profile_button").performScrollTo().performClick()
        compose.onNodeWithTag("profile_tab_statistics").performClick()
        compose.onNodeWithTag("stat_games").assertIsDisplayed().assertTextContains("1")
        compose.onNodeWithTag("stat_rounds").assertTextContains("2")
        compose.onNodeWithTag("stat_timed_out").assertIsDisplayed().assertTextContains("1")
        compose.onNodeWithTag("stats_times").assertIsDisplayed()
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
        compose.onNodeWithTag("stats_filters").performClick()
        compose.onNodeWithTag("${filter}_$choice").performScrollTo().performClick()
        compose.onNodeWithText(text(R.string.close)).performClick()
        compose.waitForIdle()
    }

    // Opens a badge's details from its pin, checks the texts and closes them again.
    private fun showBadge(badge: String, vararg texts: String) {
        compose.onNodeWithTag("badge_$badge").assertIsDisplayed().performClick()
        texts.forEach { compose.onNode(hasText(it) and isDialogText()).assertIsDisplayed() }
        compose.onNodeWithText(text(R.string.close)).performClick()
        compose.onNodeWithTag("badge_detail").assertDoesNotExist()
    }

    private fun isDialogText() = hasAnyAncestor(isDialog())

    @Test
    fun collectionShowsOnlyDrawings() {
        val names = DoodleNames(compose.activity)
        compose.onNodeWithTag("profile_button").performScrollTo().performClick()
        compose.onNodeWithTag("profile_tab_drawings").performClick()
        compose
            .onNodeWithTag("collection_easy")
            .assertIsDisplayed()
            .assertTextContains(text(R.string.badge_progress, 1, 150))
        compose.onNodeWithTag("drawings_button").assertIsDisplayed().performClick()
        compose.waitUntil(LOAD_TIMEOUT_MS) { exists("drawing_apple") }
        compose
            .onNodeWithTag("drawing_apple")
            .assertTextContains(names.displayName("apple"))
            .assert(hasContentDescription(text(R.string.drawings_recognized_description, 1)))
        compose.onNodeWithTag("collection_grid").performScrollToNode(hasTestTag("drawing_cat"))
        compose.onNodeWithTag("drawing_cat").assertTextContains(text(R.string.drawings_missed))
        compose.onNodeWithTag("collection_grid").performScrollToNode(hasTestTag("drawing_sun"))
        compose.onNodeWithTag("drawing_sun").assertTextContains(text(R.string.drawings_not_drawn))
        // The filters scroll with the drawings. Difficult replaces the Easy drawings and starts at its top.
        compose.onNodeWithTag("collection_grid").performScrollToNode(hasTestTag("collection_tab_hard"))
        compose.onNodeWithTag("collection_tab_hard").performClick()
        val firstHard = catalog(DrawingDifficulty.HARD).first()
        compose.waitUntil(LOAD_TIMEOUT_MS) { exists("drawing_$firstHard") }
        compose.onNodeWithTag("drawing_$firstHard").assertIsDisplayed()
        assertFalse(exists("drawing_apple"))
    }

    @Test
    fun collectionKeepsScrollPosition() {
        val easy = catalog(DrawingDifficulty.EASY)
        compose.onNodeWithTag("profile_button").performScrollTo().performClick()
        compose.onNodeWithTag("profile_tab_drawings").performClick()
        compose.onNodeWithTag("drawings_button").performClick()
        compose.waitUntil(LOAD_TIMEOUT_MS) { exists("drawing_${easy.first()}") }
        // The filters are the grid's first item.
        compose.onNodeWithTag("collection_grid").performScrollToIndex(SCROLLED_TILE + 1)
        compose.onNodeWithTag("drawing_${easy[SCROLLED_TILE]}").assertIsDisplayed()
        // The new activity reads the catalog again on the IO dispatcher, which the test does not wait for. Until it
        // arrives the grid must not settle on its top.
        compose.activityRule.scenario.recreate()
        compose.waitUntil(LOAD_TIMEOUT_MS) { isDisplayed("drawing_${easy[SCROLLED_TILE]}") }
        assertFalse(exists("drawing_${easy.first()}"))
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
