/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.semantics.ScrollAxisRange
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.SemanticsPropertyKey
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.DeviceConfigurationOverride
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.FontScale
import androidx.compose.ui.test.ForcedSize
import androidx.compose.ui.test.Locales
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.then
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.intl.LocaleList
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.toSize
import androidx.test.platform.app.InstrumentationRegistry
import de.koehlerspeyer.games.kritzelguess.R
import de.koehlerspeyer.games.kritzelguess.data.PlayerProfile
import de.koehlerspeyer.games.kritzelguess.game.Badge
import de.koehlerspeyer.games.kritzelguess.game.GameFormat
import de.koehlerspeyer.games.kritzelguess.game.GameKey
import de.koehlerspeyer.games.kritzelguess.game.GameMode
import de.koehlerspeyer.games.kritzelguess.game.GameTally
import de.koehlerspeyer.games.kritzelguess.game.PlayMode
import de.koehlerspeyer.games.kritzelguess.game.PlayedGame
import de.koehlerspeyer.games.kritzelguess.game.PlayedRound
import de.koehlerspeyer.games.kritzelguess.game.PlayerStats
import de.koehlerspeyer.games.kritzelguess.game.RoundKey
import de.koehlerspeyer.games.kritzelguess.game.RoundTally
import de.koehlerspeyer.games.kritzelguess.game.StatsOutcome
import de.koehlerspeyer.games.kritzelguess.game.record
import de.koehlerspeyer.games.kritzelguess.ml.DrawingDifficulty
import de.koehlerspeyer.games.kritzelguess.multiplayer.PlayerSymbol
import de.koehlerspeyer.games.kritzelguess.openProfileTab
import de.koehlerspeyer.games.kritzelguess.tapDialogButton
import de.koehlerspeyer.games.kritzelguess.ui.theme.KritzelGuessTheme
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

/**
 * Every tab of the profile page in every language on a small phone and the Galaxy S25, each with normal and 200 % text,
 * a tablet in both orientations and just above the wide breakpoint with normal and 200 % text, with a full, an empty, a
 * four-digit and a five-digit history: on the S25 and the tablets at normal text no tab scrolls, except the statistics
 * of five-digit counts on the S25, which may; every pin, statistic and the times table stay inside the page, keep their
 * text inside and never break a word across lines, and the wide layout puts the hat beside the badges. An active filter
 * keeps its summary whole, a tiny window keeps every tab and tab name whole and in reach, and switching layouts keeps
 * the chosen tab and its scroll position.
 */
@OptIn(ExperimentalTestApi::class)
class ProfileLayoutTest {
    @get:Rule val compose = createComposeRule()

    private var shown by mutableStateOf<ProfileCase?>(null)

    @Test
    fun tabsFitPhonesAndTablets() {
        showCases()
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val locales = context.resources.getStringArray(R.array.supported_language_tags)
        val problems =
            locales
                .flatMap { locale ->
                    PageSize.entries
                        .filterNot { it == PageSize.TINY_LARGE_TEXT }
                        .flatMap { size ->
                            listOf(STATS, PlayerStats(), FOUR_DIGIT_HISTORY, LONG_HISTORY).map {
                                ProfileCase(locale = locale, size = size, stats = it)
                            }
                        }
                }
                .flatMap { case ->
                    shown = case
                    compose.waitForIdle()
                    // The long histories change only the numbers.
                    val tabs = if (case.stats.isLong) listOf(ProfileTab.STATISTICS) else ProfileTab.entries
                    tabs.flatMap { tab ->
                        compose.openProfileTab(tab.name.lowercase())
                        compose.waitForIdle()
                        problems(case, tab)
                    }
                }
        assertTrue(problems.joinToString(separator = "\n", prefix = "\n"), problems.isEmpty())
    }

    private fun problems(case: ProfileCase, tab: ProfileTab): List<String> {
        val where = "$case ${tab.name.lowercase()}"
        val page = compose.onNodeWithTag("profile_page").fetchSemanticsNode().layoutBounds()
        val cards =
            compose
                .onAllNodes(
                    tagStartsWith("badge_") or
                        tagStartsWith("stat_") or
                        hasTestTag("stats_times") or
                        hasTestTag("stats_filter_summary") or
                        tagStartsWith("collection_") or
                        tagStartsWith("profile_tab_"),
                    useUnmergedTree = true,
                )
                .fetchSemanticsNodes()
        // Tabs may scroll sideways when very large text leaves a name no room.
        val outside =
            cards
                .filterNot { it.tag.startsWith("profile_tab_") }
                .mapNotNull { card ->
                    val bounds = card.layoutBounds()
                    "$where: ${card.tag} leaves the page"
                        .takeIf {
                            bounds.left < page.left - TOLERANCE || bounds.right > page.right + TOLERANCE
                        }
                }
        val spilled = cards.flatMap { card ->
            val bounds = card.layoutBounds()
            card.descendants().mapNotNull { child ->
                "$where: text in ${card.tag} spills out".takeUnless { bounds.inflate(TOLERANCE).contains(child) }
            }
        }
        // A word split over lines means its text got too little width; so does a cut-off tab name. A statistic whose
        // lines need more height than its row gives them is cut off at the bottom.
        val broken = cards.flatMap { card ->
            val isTab = card.tag.startsWith("profile_tab_")
            val isStat = card.tag.startsWith("stat_")
            card
                .textLayouts()
                .filter { it.breaksInsideWord() || isTab && it.isCut() || isStat && it.didOverflowHeight }
                .map { "$where: ${card.tag} breaks or cuts ${it.text}" }
        }
        val besides =
            if (tab == ProfileTab.BADGES && case.size.viewport.width >= WIDE_MIN_WIDTH) {
                val hat = compose.onNodeWithTag("profile_hat").fetchSemanticsNode().layoutBounds()
                val badge = compose.onNodeWithTag("badge_regular").fetchSemanticsNode().layoutBounds()
                listOfNotNull("$where: the hat is not beside the badges".takeIf { hat.right > badge.left })
            } else {
                emptyList()
            }
        return missing(case, tab).map { "$where: $it is missing" } +
            outside +
            spilled.distinct() +
            broken +
            besides +
            scrolling(case, where)
    }

    // A page that should fit scrolls neither down nor sideways, as the tabs would when their names lacked room. Only
    // the statistics of five-digit counts may scroll down on the S25.
    private fun scrolling(case: ProfileCase, where: String): List<String> {
        if (!case.size.isFitting) return emptyList()
        val isScrollAllowed = case.stats == LONG_HISTORY && case.size == PageSize.GALAXY_S25
        val down = if (isScrollAllowed) 0f else scrollRange(SemanticsProperties.VerticalScrollAxisRange)
        val sideways = scrollRange(SemanticsProperties.HorizontalScrollAxisRange)
        return listOfNotNull(
            "$where scrolls by $down px".takeIf { down > 0f },
            "$where: the tabs scroll sideways by $sideways px".takeIf { sideways > 0f },
        )
    }

    // Without these the checks above would pass on a tab that never showed its pins, statistics or collection.
    private fun missing(case: ProfileCase, tab: ProfileTab): List<String> {
        val expected =
            when (tab) {
                ProfileTab.BADGES ->
                    listOf("badge_regular", "profile_hat") + listOfNotNull("new_sticker".takeIf { case.stats == STATS })
                ProfileTab.DRAWINGS -> listOf("collection_all")
                ProfileTab.STATISTICS ->
                    if (case.stats.games.isEmpty()) listOf("stats_empty") else listOf("stat_games", "stats_times")
            }
        return expected.filterNot { tag ->
            compose.onAllNodes(hasTestTag(tag), useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()
        }
    }

    private fun scrollRange(axis: SemanticsPropertyKey<ScrollAxisRange>): Float =
        compose.onAllNodes(SemanticsMatcher.keyIsDefined(axis)).fetchSemanticsNodes().maxOfOrNull {
            it.config[axis].maxValue()
        } ?: 0f

    // The longest choices in every filter: their summary beside the chip stays whole, also at 200 % text.
    @Test
    fun filterSummaryFits() {
        showCases()
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val locales = context.resources.getStringArray(R.array.supported_language_tags)
        val problems =
            locales
                .flatMap { locale ->
                    listOf(PageSize.GALAXY_S25, PageSize.S25_LARGE_TEXT).map {
                        ProfileCase(locale = locale, size = it, stats = STATS)
                    }
                }
                .flatMap { case ->
                    shown = case
                    compose.waitForIdle()
                    compose.openProfileTab("statistics")
                    compose.onNodeWithTag("stats_filters").performClick()
                    listOf("stats_mode_multiplayer", "stats_format_points_challenge", "stats_difficulty_medium")
                        .forEach {
                            compose.onNodeWithTag(it).performScrollTo().performClick()
                        }
                    compose.tapDialogButton(hasTestTag("stats_filters_close"))
                    compose.waitForIdle()
                    problems(case, ProfileTab.STATISTICS) +
                        listOfNotNull(
                            "$case: the filter summary is missing"
                                .takeIf {
                                    compose.onAllNodesWithTag("stats_filter_summary").fetchSemanticsNodes().isEmpty()
                                },
                        )
                }
        assertTrue(problems.joinToString(separator = "\n", prefix = "\n"), problems.isEmpty())
    }

    // A tiny split-screen window with 200 % text: the bar and tabs fill most of it, so the whole page scrolls and the
    // content of every tab can still be brought into view, starting from a tab other than the one the page opens on.
    // Japanese tab names, wrapping between any two characters, would need more lines than a tab shows, so the tabs
    // scroll sideways and keep them whole. A scrolling tab is no wider than the window, so a long name such as the
    // Filipino one for statistics shrinks or wraps to show whole. The bar gives Player 1's name and badge count a row
    // of their own, so the name shows whole and the count breaks no word.
    @Test
    fun tabsStayReachableInTinyWindows() {
        showCases()
        val content =
            mapOf(
                ProfileTab.STATISTICS to "stats_times",
                ProfileTab.DRAWINGS to "drawings_button",
                ProfileTab.BADGES to "badge_regular",
            )
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val locales = context.resources.getStringArray(R.array.supported_language_tags)
        val problems = locales.flatMap { locale ->
            shown = ProfileCase(locale = locale, size = PageSize.TINY_LARGE_TEXT, stats = STATS)
            compose.waitForIdle()
            val window = compose.onNodeWithTag("profile_page").fetchSemanticsNode().layoutBounds().width
            val cut =
                compose
                    .onAllNodes(tagStartsWith("profile_tab_"), useUnmergedTree = true)
                    .fetchSemanticsNodes()
                    .flatMap { tab ->
                        val bounds = tab.layoutBounds()
                        val names = tab.textLayouts().filter { it.isCut() }.map { it.text }
                        val isSpilled = tab.descendants().any { !bounds.inflate(TOLERANCE).contains(it) }
                        listOfNotNull(
                            "[$locale] ${tab.tag} is wider than the window"
                                .takeIf {
                                    bounds.width > window + TOLERANCE
                                },
                            "[$locale] text spills out of ${tab.tag}".takeIf { isSpilled },
                        ) + names.map { "[$locale] the tab name $it is cut" }
                    }
            val header =
                listOf("profile_page_name", "profile_badge_count").flatMap { tag ->
                    compose
                        .onNodeWithTag(tag, useUnmergedTree = true)
                        .fetchSemanticsNode()
                        .textLayouts()
                        .filter { text ->
                            text.isCut() ||
                                text.breaksInsideWord() ||
                                (0 until text.lineCount).any(text::isLineEllipsized)
                        }
                        .map { "[$locale] the bar cuts ${it.text}" }
                }
            val unreachable = content.filterNot { (tab, tag) ->
                // The page first, then the tab: a scroll to a node moves only the innermost list around it.
                runCatching {
                    compose.openProfileTab(tab.name.lowercase())
                    compose.onNodeWithTag("profile_content").performScrollTo()
                    compose.onNodeWithTag(tag).performScrollTo().assertIsDisplayed()
                }
                    .isSuccess
            }
            cut + header + unreachable.map { (tab, tag) -> "[$locale] $tag on ${tab.name.lowercase()} is out of reach" }
        }
        assertTrue(problems.joinToString(separator = "\n", prefix = "\n"), problems.isEmpty())
    }

    private fun showCases() {
        compose.setContent {
            shown?.let { case ->
                DeviceConfigurationOverride(
                    DeviceConfigurationOverride.ForcedSize(case.size.viewport) then
                        DeviceConfigurationOverride.FontScale(case.size.fontScale) then
                        DeviceConfigurationOverride.Locales(LocaleList(case.locale)),
                ) {
                    KritzelGuessTheme {
                        key(case) {
                            ProfileScreen(profile = PROFILE, stats = case.stats, onSave = { false }, onBack = {})
                        }
                    }
                }
            }
        }
    }

    private fun tagStartsWith(prefix: String) =
        SemanticsMatcher("test tag starts with $prefix") {
            it.config.getOrNull(SemanticsProperties.TestTag)?.startsWith(prefix) == true
        }

    internal companion object {
        const val TOLERANCE = 1f
        val WIDE_MIN_WIDTH = 840.dp
        val PROFILE = PlayerProfile("Maximilian", PlayerSymbol.STAG)

        // Before STATS: companion properties start in order, and the games below read it.
        val LIMIT_MS = DrawingDifficulty.EASY.defaultRoundDurationMs

        // Badges seen before plus a solo, a pass-and-play and an All you can draw game: every statistic has a value,
        // the scores are wider than four digits, the badges these games raise carry New stickers, and the secret
        // badges stay hidden.
        val STATS =
            PlayerStats(badges = mapOf(Badge.REGULAR to 2, Badge.LIGHTNING to 3))
                .record(game(key = "solo", mode = PlayMode.SOLO, format = GameFormat.POINTS_CHALLENGE, rank = null))
                .record(
                    game(key = "party", mode = PlayMode.PASS_AND_PLAY, format = GameFormat.POINTS_CHALLENGE, rank = 1),
                )
                .record(game(key = "streak", mode = PlayMode.SOLO, format = GameFormat.ALL_YOU_CAN_DRAW, rank = null))

        // Years of play: counts of up to five digits, which leave each statistic's label the least room beside its
        // number, and an All you can draw game whose best streak and average, side by side for solo games of that
        // format, both have five digits. Fours are the widest digits in the app's font.
        val LONG_HISTORY =
            PlayerStats(
                rounds =
                    DrawingDifficulty.entries.associate { difficulty ->
                        RoundKey(mode = PlayMode.SOLO, format = GameFormat.POINTS_CHALLENGE, difficulty = difficulty) to
                            RoundTally(
                                rounds = 33_333,
                                recognized = 22_222,
                                timedOut = 5_555,
                                skipped = 3_333,
                                writingDetected = 2_222,
                                leftEarly = 1_111,
                                recognitionTotalMs = 22_222L * 9_000,
                                fastestMs = 1_200,
                                slowestMs = 59_000,
                            )
                    },
                games =
                    mapOf(
                        GameKey(PlayMode.SOLO, GameFormat.POINTS_CHALLENGE, GameMode.INCREASING) to
                            GameTally(finished = 4_999, endedEarly = 9_999, perfect = 2_499, scoreTotal = 22_215_556),
                        GameKey(PlayMode.PASS_AND_PLAY, GameFormat.POINTS_CHALLENGE, GameMode.INCREASING) to
                            GameTally(finished = 4_999, wins = 4_999, scoreTotal = 22_215_556, bestScore = 99_999),
                        GameKey(PlayMode.SOLO, GameFormat.ALL_YOU_CAN_DRAW, GameMode.INCREASING) to
                            GameTally(finished = 1, recognized = 44_444, bestStreak = 44_444, streakTotal = 44_444),
                    ),
            )

        // Recognized at once and late on all three difficulties, out of time and skipped, so every way a round ends
        // is counted and the times table has a column per difficulty.
        fun game(key: String, mode: PlayMode, format: GameFormat, rank: Int?): PlayedGame {
            val rounds =
                listOf(
                    round(id = "apple", outcome = StatsOutcome.RECOGNIZED, elapsedMs = 3_000),
                    round(id = "tree", outcome = StatsOutcome.RECOGNIZED, elapsedMs = 17_000),
                    round(
                        id = "violin",
                        outcome = StatsOutcome.RECOGNIZED,
                        elapsedMs = 9_000,
                        difficulty = DrawingDifficulty.MEDIUM,
                    ),
                    round(
                        id = "submarine",
                        outcome = StatsOutcome.RECOGNIZED,
                        elapsedMs = 12_500,
                        difficulty = DrawingDifficulty.HARD,
                    ),
                    round(id = "cat", outcome = StatsOutcome.TIMED_OUT, elapsedMs = LIMIT_MS),
                    round(id = "sun", outcome = StatsOutcome.SKIPPED, elapsedMs = 2_000),
                )
            return PlayedGame(
                key = key,
                mode = mode,
                format = format,
                gameMode = GameMode.INCREASING,
                rounds = rounds,
                isFinished = true,
                score = 12_345,
                playerCount = if (mode.isMultiplayer) 2 else 1,
                rank = rank,
            )
        }

        fun round(
            id: String,
            outcome: StatsOutcome,
            elapsedMs: Long,
            difficulty: DrawingDifficulty = DrawingDifficulty.EASY,
        ) =
            PlayedRound(
                targetId = id,
                difficulty = difficulty,
                outcome = outcome,
                elapsedMs = elapsedMs,
                timeLimitMs = difficulty.defaultRoundDurationMs,
            )
    }
}

private val SemanticsNode.tag: String
    get() = config.getOrNull(SemanticsProperties.TestTag).orEmpty()

// Unclipped bounds: a child cut off by its card would otherwise look as if it fit.
private fun SemanticsNode.layoutBounds(): Rect {
    val coordinates = layoutInfo.coordinates
    return Rect(offset = coordinates.positionInRoot(), size = coordinates.size.toSize())
}

private fun SemanticsNode.descendants(): List<Rect> = children.flatMap { listOf(it.layoutBounds()) + it.descendants() }

private fun SemanticsNode.textLayouts(): List<TextLayoutResult> {
    val layouts = mutableListOf<TextLayoutResult>()
    config.getOrNull(SemanticsActions.GetTextLayoutResult)?.action?.invoke(layouts)
    return layouts + children.flatMap { it.textLayouts() }
}

private val TextLayoutResult.text: String
    get() = layoutInput.text.text

// Line widths, not the paragraph's: a tab in a scrolling row is laid out without a width limit. A pixel absorbs
// rounding.
private const val LINE_TOLERANCE = 1f

private fun TextLayoutResult.isCut(): Boolean =
    multiParagraph.didExceedMaxLines ||
        (0 until lineCount).any { line -> getLineRight(line) - getLineLeft(line) > size.width + LINE_TOLERANCE }

// Chinese, Japanese and Korean text may wrap between any two characters; other scripts only between words.
private fun TextLayoutResult.breaksInsideWord(): Boolean =
    (1 until lineCount).any { line ->
        val at = getLineStart(line)
        at in 1 until text.length && text[at - 1].isWordLetter() && text[at].isWordLetter()
    }

private fun Char.isWordLetter(): Boolean = isLetter() && Character.UnicodeScript.of(code) !in WRAP_ANYWHERE

private val WRAP_ANYWHERE =
    setOf(
        Character.UnicodeScript.HAN,
        Character.UnicodeScript.HIRAGANA,
        Character.UnicodeScript.KATAKANA,
        Character.UnicodeScript.HANGUL,
    )

private fun Rect.contains(other: Rect): Boolean =
    other.left >= left && other.top >= top && other.right <= right && other.bottom <= bottom

private data class ProfileCase(val locale: String, val size: PageSize, val stats: PlayerStats) {
    override fun toString() = "${size.name.lowercase()} [$locale]${stats.label}"
}

// [isFitting]: no tab may scroll. The Galaxy S25 leaves 360 × 697 dp between the status and three-button navigation
// bars.
internal enum class PageSize(val viewport: DpSize, val fontScale: Float = 1f, val isFitting: Boolean = true) {
    SMALL_PHONE(DpSize(width = 320.dp, height = 640.dp), isFitting = false),
    SMALL_PHONE_LARGE_TEXT(DpSize(width = 320.dp, height = 640.dp), fontScale = 2f, isFitting = false),
    GALAXY_S25(DpSize(width = 360.dp, height = 697.dp)),
    S25_LARGE_TEXT(DpSize(width = 360.dp, height = 697.dp), fontScale = 2f, isFitting = false),
    TABLET_PORTRAIT(DpSize(width = 800.dp, height = 1232.dp)),
    TABLET_LANDSCAPE(DpSize(width = 1280.dp, height = 752.dp)),

    // Some dp above the 840 dp breakpoint: ForcedSize rounds to whole pixels, which can land just below it.
    WIDE_BREAKPOINT(DpSize(width = 848.dp, height = 752.dp)),
    WIDE_LARGE_TEXT(DpSize(width = 848.dp, height = 752.dp), fontScale = 2f, isFitting = false),

    // Only for reaching each tab: words this large in so little room may break.
    TINY_LARGE_TEXT(DpSize(width = 220.dp, height = 220.dp), fontScale = 2f, isFitting = false),
}
