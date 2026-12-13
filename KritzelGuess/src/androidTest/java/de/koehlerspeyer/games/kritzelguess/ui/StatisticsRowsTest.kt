/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.DeviceConfigurationOverride
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.FontScale
import androidx.compose.ui.test.ForcedSize
import androidx.compose.ui.test.Locales
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.then
import androidx.compose.ui.text.intl.LocaleList
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.test.platform.app.InstrumentationRegistry
import de.koehlerspeyer.games.kritzelguess.R
import de.koehlerspeyer.games.kritzelguess.game.GameFormat
import de.koehlerspeyer.games.kritzelguess.game.GameKey
import de.koehlerspeyer.games.kritzelguess.game.GameMode
import de.koehlerspeyer.games.kritzelguess.game.GameTally
import de.koehlerspeyer.games.kritzelguess.game.ModeFilter
import de.koehlerspeyer.games.kritzelguess.game.PlayMode
import de.koehlerspeyer.games.kritzelguess.game.PlayerStats
import de.koehlerspeyer.games.kritzelguess.game.RoundKey
import de.koehlerspeyer.games.kritzelguess.game.RoundTally
import de.koehlerspeyer.games.kritzelguess.game.StatsFilter
import de.koehlerspeyer.games.kritzelguess.ml.DrawingDifficulty
import de.koehlerspeyer.games.kritzelguess.tapDialogButton
import de.koehlerspeyer.games.kritzelguess.ui.ProfileLayoutTest.Companion.LONG_HISTORY
import de.koehlerspeyer.games.kritzelguess.ui.ProfileLayoutTest.Companion.PROFILE
import de.koehlerspeyer.games.kritzelguess.ui.theme.KritzelGuessTheme
import java.util.Locale
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalTestApi::class)
class StatisticsRowsTest {
    @get:Rule val compose = createComposeRule()

    // Solo All you can draw games show the best streak beside the average per game. Both with five digits, they do not
    // fit a Galaxy S25 beside their labels in every language; there each label goes under its number, and the two
    // statistics keep their row within the page, with no word broken.
    @Test
    fun wideNumbersKeepTheirRow() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val locales = context.resources.getStringArray(R.array.supported_language_tags).toList()
        var locale by mutableStateOf(locales.first())
        compose.setContent {
            DeviceConfigurationOverride(
                DeviceConfigurationOverride.ForcedSize(GALAXY_S25) then
                    DeviceConfigurationOverride.FontScale(1f) then
                    DeviceConfigurationOverride.Locales(LocaleList(locale)),
            ) {
                KritzelGuessTheme {
                    Box(Modifier.padding(horizontal = PAGE_PADDING)) {
                        StatisticsPanel(
                            stats = LONG_HISTORY,
                            summaries = remember { FilterSummaries(LONG_HISTORY) },
                            filter = SOLO_STREAKS,
                            onFilter = {},
                            modifier = Modifier.testTag("panel"),
                        )
                    }
                }
            }
        }
        val problems = locales.flatMap { tag ->
            compose.runOnIdle { locale = tag }
            val panel = node("panel")
            val streak = node("stat_best_streak")
            val average = node("stat_per_game")
            listOfNotNull(
                "[$tag] the best streak and the average do not share a row"
                    .takeIf {
                        streak.positionInRoot.y != average.positionInRoot.y
                    },
                "[$tag] the average leaves the page"
                    .takeIf {
                        average.positionInRoot.x + average.size.width > panel.positionInRoot.x + panel.size.width + 1
                    },
            ) + compose.brokenWords(Locale.forLanguageTag(tag)).map { "[$tag] $it breaks a word" }
        }
        assertTrue(problems.joinToString(separator = "\n", prefix = "\n"), problems.isEmpty())
    }

    // Six-digit counts with larger text on a Galaxy S25: each statistic's width comes from its number as drawn, so a
    // label beside or under a number this wide keeps every word whole and no statistic leaves the page.
    @Test
    fun sixDigitCountsKeepTheirWords() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val locales = context.resources.getStringArray(R.array.supported_language_tags).toList()
        var locale by mutableStateOf(locales.first())
        var fontScale by mutableFloatStateOf(FONT_SCALES.first())
        compose.setContent {
            DeviceConfigurationOverride(
                DeviceConfigurationOverride.ForcedSize(GALAXY_S25) then
                    DeviceConfigurationOverride.FontScale(fontScale) then
                    DeviceConfigurationOverride.Locales(LocaleList(locale)),
            ) {
                KritzelGuessTheme {
                    Box(Modifier.padding(horizontal = PAGE_PADDING)) {
                        StatisticsPanel(
                            stats = SIX_DIGITS,
                            summaries = remember { FilterSummaries(SIX_DIGITS) },
                            filter = StatsFilter(),
                            onFilter = {},
                            modifier = Modifier.testTag("panel"),
                        )
                    }
                }
            }
        }
        val problems =
            FONT_SCALES.flatMap { scale -> locales.map { scale to it } }
                .flatMap { (scale, tag) ->
                    compose.runOnIdle {
                        fontScale = scale
                        locale = tag
                    }
                    val panel = node("panel")
                    val right = panel.positionInRoot.x + panel.size.width + 1
                    val outside =
                        compose
                            .onAllNodes(
                                SemanticsMatcher("a statistic") { it.tag().startsWith("stat_") },
                                useUnmergedTree = true,
                            )
                            .fetchSemanticsNodes()
                            .filter { it.positionInRoot.x + it.size.width > right }
                            .map { "[$tag $scale] ${it.tag()} leaves the page" }
                    outside + compose.brokenWords(Locale.forLanguageTag(tag)).map { "[$tag $scale] $it breaks a word" }
                }
        assertTrue(problems.joinToString(separator = "\n", prefix = "\n"), problems.isEmpty())
    }

    // A long history narrowed to one game and difficulty, with wide five-digit counts: the filters' summary wraps
    // under their chip and many labels wrap, yet the statistics fit a Galaxy S25 without scrolling, with no word
    // broken, in every language and at the screen densities such a phone may have, which round text differently.
    @Test
    fun filteredLongHistoryFits() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val locales = context.resources.getStringArray(R.array.supported_language_tags).toList()
        var locale by mutableStateOf(locales.first())
        var density by mutableFloatStateOf(DENSITIES.first())
        compose.setContent {
            DeviceConfigurationOverride(
                DeviceConfigurationOverride.ForcedSize(GALAXY_S25) then
                    DeviceConfigurationOverride.FontScale(1f) then
                    DeviceConfigurationOverride.Locales(LocaleList(locale)),
            ) {
                // The test device may lack the pixels for a dense S25, so the screen keeps its size in dp and may
                // reach past the window.
                CompositionLocalProvider(LocalDensity provides Density(density = density, fontScale = 1f)) {
                    KritzelGuessTheme {
                        Box(Modifier.requiredSize(GALAXY_S25)) {
                            ProfileScreen(profile = PROFILE, stats = FILTERED_HISTORY, onSave = { false }, onBack = {})
                        }
                    }
                }
            }
        }
        // The page may reach past a small device's window at these densities, so the steps on it act without touch.
        // The dialog takes the device's own window, which may be short, so its controls may need scrolling to.
        compose.onNodeWithTag("profile_tab_statistics").performSemanticsAction(SemanticsActions.OnClick)
        compose.onNodeWithTag("profile_tab_statistics").assertIsSelected()
        compose.onNodeWithTag("stats_filters").performSemanticsAction(SemanticsActions.OnClick)
        listOf("stats_format_points_challenge", "stats_difficulty_medium").forEach {
            compose.onNodeWithTag(it).performScrollTo().performClick().assertIsSelected()
        }
        compose.tapDialogButton(hasTestTag("stats_filters_close"))
        compose.onNodeWithTag("stats_filters_close").assertDoesNotExist()
        val scrolling = SemanticsMatcher.keyIsDefined(SemanticsProperties.VerticalScrollAxisRange)
        val problems =
            DENSITIES.flatMap { dpi -> locales.map { dpi to it } }
                .flatMap { (dpi, tag) ->
                    compose.runOnIdle {
                        density = dpi
                        locale = tag
                    }
                    val ranges =
                        compose.onAllNodes(scrolling, useUnmergedTree = true).fetchSemanticsNodes().map {
                            it.config[SemanticsProperties.VerticalScrollAxisRange].maxValue()
                        }
                    val isFiltered =
                        compose.onAllNodesWithTag("stats_filter_summary").fetchSemanticsNodes().isNotEmpty()
                    listOfNotNull(
                        "[$tag] the filters are not applied".takeUnless { isFiltered },
                        "[$tag $dpi] the page scrolls by ${ranges.max()} px".takeIf { ranges.max() > 0f },
                    ) + compose.brokenWords(Locale.forLanguageTag(tag)).map { "[$tag $dpi] $it breaks a word" }
                }
        assertTrue(problems.joinToString(separator = "\n", prefix = "\n"), problems.isEmpty())
    }

    private fun node(tag: String): SemanticsNode = compose.onNodeWithTag(tag).fetchSemanticsNode()

    private fun SemanticsNode.tag(): String = config.getOrElse(SemanticsProperties.TestTag) { "" }

    private companion object {
        val GALAXY_S25 = DpSize(width = 360.dp, height = 697.dp)
        val PAGE_PADDING = 20.dp

        // Pixels per dp: the Galaxy S25's own, 1,080 pixels for 360 dp, and those of 420, 380 and 320 dpi.
        val DENSITIES = listOf(3f, 2.625f, 2.375f, 2f)
        val SOLO_STREAKS = StatsFilter(mode = ModeFilter.SOLO, format = GameFormat.ALL_YOU_CAN_DRAW)

        // Larger text as Android's settings offer it, up to 200 %.
        val FONT_SCALES = listOf(1.3f, 1.5f, 2f)

        // Hundreds of thousands of rounds and games: the counts, the best streak and its average have six digits.
        val SIX_DIGITS =
            PlayerStats(
                rounds =
                    mapOf(
                        RoundKey(PlayMode.SOLO, GameFormat.POINTS_CHALLENGE, DrawingDifficulty.MEDIUM) to
                            RoundTally(
                                rounds = 944_444,
                                recognized = 444_444,
                                timedOut = 244_444,
                                skipped = 144_444,
                                writingDetected = 104_444,
                                leftEarly = 100_000,
                                recognitionTotalMs = 444_444L * 9_000,
                                fastestMs = 1_200,
                                slowestMs = 59_000,
                            ),
                    ),
                games =
                    mapOf(
                        GameKey(PlayMode.SOLO, GameFormat.POINTS_CHALLENGE, GameMode.MEDIUM) to
                            GameTally(
                                finished = 444_444,
                                endedEarly = 144_444,
                                perfect = 244_444,
                                scoreTotal = 4_444L * 444_444,
                                bestScore = 444_444,
                            ),
                        GameKey(PlayMode.SOLO, GameFormat.ALL_YOU_CAN_DRAW, GameMode.MEDIUM) to
                            GameTally(
                                finished = 4_444,
                                recognized = 444_444,
                                bestStreak = 444_444,
                                streakTotal = 444_444 * 4_444,
                            ),
                    ),
            )

        private val challenge =
            GameTally(
                finished = 14_444,
                endedEarly = 6_222,
                recognized = 34_666,
                scoreTotal = 4_444L * 14_444,
                bestScore = 4_444,
            )

        // Thousands of Points challenge games on medium, alone and with others: fours are the widest digits in the
        // app's font, and on a phone the early endings' label takes three lines in Filipino.
        val FILTERED_HISTORY =
            PlayerStats(
                rounds =
                    listOf(PlayMode.SOLO, PlayMode.PASS_AND_PLAY).associate { mode ->
                        RoundKey(mode, GameFormat.POINTS_CHALLENGE, DrawingDifficulty.MEDIUM) to
                            RoundTally(
                                rounds = 49_999,
                                recognized = 22_222,
                                timedOut = 4_444,
                                skipped = 1_000,
                                writingDetected = 2_222,
                                leftEarly = 2_222,
                                recognitionTotalMs = 22_222L * 9_000,
                                fastestMs = 1_200,
                                slowestMs = 59_000,
                            )
                    },
                games =
                    mapOf(
                        GameKey(PlayMode.SOLO, GameFormat.POINTS_CHALLENGE, GameMode.MEDIUM) to
                            challenge.copy(perfect = 14_444),
                        GameKey(PlayMode.PASS_AND_PLAY, GameFormat.POINTS_CHALLENGE, GameMode.MEDIUM) to
                            challenge.copy(wins = 14_444),
                    ),
            )
    }
}
