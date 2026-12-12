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
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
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
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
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
import de.koehlerspeyer.games.kritzelguess.game.GameMode
import de.koehlerspeyer.games.kritzelguess.game.PlayMode
import de.koehlerspeyer.games.kritzelguess.game.PlayedGame
import de.koehlerspeyer.games.kritzelguess.game.PlayedRound
import de.koehlerspeyer.games.kritzelguess.game.PlayerStats
import de.koehlerspeyer.games.kritzelguess.game.StatsOutcome
import de.koehlerspeyer.games.kritzelguess.game.record
import de.koehlerspeyer.games.kritzelguess.ml.DrawingDifficulty
import de.koehlerspeyer.games.kritzelguess.multiplayer.PlayerSymbol
import de.koehlerspeyer.games.kritzelguess.ui.theme.KritzelGuessTheme
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

/**
 * Every tab of the profile page in every language on a small phone, the Galaxy S25, a tablet in both orientations and
 * just above the wide breakpoint with normal and 200 % text, with a full and an empty history: on the S25 and the
 * tablets at normal text no tab scrolls, every pin, statistic and the times table stay inside the page, keep their text
 * inside and never break a word across lines, and the wide layout puts the hat beside the badges. Switching layouts
 * keeps the chosen tab.
 */
@OptIn(ExperimentalTestApi::class)
class ProfileLayoutTest {
    @get:Rule val compose = createComposeRule()

    private var shown by mutableStateOf<ProfileCase?>(null)

    @Test
    fun tabsFitPhonesAndTablets() {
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
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val locales = context.resources.getStringArray(R.array.supported_language_tags)
        val problems =
            locales
                .flatMap { locale ->
                    PageSize.entries.flatMap { size ->
                        listOf(STATS, PlayerStats()).map { ProfileCase(locale = locale, size = size, stats = it) }
                    }
                }
                .flatMap { case ->
                    shown = case
                    compose.waitForIdle()
                    ProfileTab.entries.flatMap { tab ->
                        compose.onNodeWithTag("profile_tab_${tab.name.lowercase()}").performClick()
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
                        tagStartsWith("collection_") or
                        tagStartsWith("profile_tab_"),
                    useUnmergedTree = true,
                )
                .fetchSemanticsNodes()
        val outside = cards.mapNotNull { card ->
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
        // A word split over lines means its text got too little width; so does a cut-off tab name.
        val broken = cards.flatMap { card ->
            val isTab = card.tag.startsWith("profile_tab_")
            card
                .textLayouts()
                .filter { it.breaksInsideWord() || isTab && it.hasVisualOverflow }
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
        val overflow = scrollRange()
        val scrolls = listOfNotNull("$where scrolls by $overflow px".takeIf { case.size.isFitting && overflow > 0f })
        // Without these the checks above would pass on a tab that never showed its pins, statistics or collection.
        val expected =
            when (tab) {
                ProfileTab.BADGES ->
                    listOf("badge_regular", "profile_hat") + listOfNotNull("new_sticker".takeIf { case.stats == STATS })
                ProfileTab.DRAWINGS -> listOf("collection_all")
                ProfileTab.STATISTICS ->
                    if (case.stats == STATS) listOf("stat_games", "stats_times") else listOf("stats_empty")
            }
        val missing = expected.filterNot { tag ->
            compose.onAllNodes(hasTestTag(tag), useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()
        }
        return missing.map { "$where: $it is missing" } + outside + spilled.distinct() + broken + besides + scrolls
    }

    private fun scrollRange(): Float {
        val axis = SemanticsProperties.VerticalScrollAxisRange
        return compose.onAllNodes(SemanticsMatcher.keyIsDefined(axis)).fetchSemanticsNodes().maxOfOrNull {
            it.config[axis].maxValue()
        } ?: 0f
    }

    @Test
    fun tabSurvivesLayoutSwitch() {
        var size by mutableStateOf(PageSize.TABLET_PORTRAIT.viewport)
        compose.setContent {
            DeviceConfigurationOverride(DeviceConfigurationOverride.ForcedSize(size)) {
                KritzelGuessTheme { ProfileScreen(profile = PROFILE, stats = STATS, onSave = { false }, onBack = {}) }
            }
        }
        compose.onNodeWithTag("profile_tab_statistics").performClick()
        compose.onNodeWithTag("stat_games").assertIsDisplayed()
        size = PageSize.TABLET_LANDSCAPE.viewport
        compose.onNodeWithTag("stat_games").assertIsDisplayed()
        size = PageSize.TABLET_PORTRAIT.viewport
        compose.onNodeWithTag("stat_games").assertIsDisplayed()
        compose.onNodeWithTag("profile_hat").assertDoesNotExist()
    }

    private fun tagStartsWith(prefix: String) =
        SemanticsMatcher("test tag starts with $prefix") {
            it.config.getOrNull(SemanticsProperties.TestTag)?.startsWith(prefix) == true
        }

    private companion object {
        const val TOLERANCE = 1f
        val WIDE_MIN_WIDTH = 840.dp
        val PROFILE = PlayerProfile("Maximilian", PlayerSymbol.STAG)

        // Before STATS: companion properties start in order, and the games below read it.
        val LIMIT_MS = DrawingDifficulty.EASY.defaultRoundDurationMs

        // Badges seen before plus a solo, a pass-and-play and an All you can draw game: every statistic has a value,
        // the badges these games raise carry New stickers, and the secret badges stay hidden.
        val STATS =
            PlayerStats(badges = mapOf(Badge.REGULAR to 2, Badge.LIGHTNING to 3))
                .record(game(key = "solo", mode = PlayMode.SOLO, format = GameFormat.POINTS_CHALLENGE, rank = null))
                .record(
                    game(key = "party", mode = PlayMode.PASS_AND_PLAY, format = GameFormat.POINTS_CHALLENGE, rank = 1),
                )
                .record(game(key = "streak", mode = PlayMode.SOLO, format = GameFormat.ALL_YOU_CAN_DRAW, rank = null))

        // Recognized at once, recognized late, out of time and skipped, so every way a round ends is counted.
        fun game(key: String, mode: PlayMode, format: GameFormat, rank: Int?): PlayedGame {
            val rounds =
                listOf(
                    round(id = "apple", outcome = StatsOutcome.RECOGNIZED, elapsedMs = 3_000),
                    round(id = "tree", outcome = StatsOutcome.RECOGNIZED, elapsedMs = 17_000),
                    round(id = "cat", outcome = StatsOutcome.TIMED_OUT, elapsedMs = LIMIT_MS),
                    round(id = "sun", outcome = StatsOutcome.SKIPPED, elapsedMs = 2_000),
                )
            return PlayedGame(
                key = key,
                mode = mode,
                format = format,
                gameMode = GameMode.EASY,
                rounds = rounds,
                isFinished = true,
                score = 1_234,
                playerCount = if (mode.isMultiplayer) 2 else 1,
                rank = rank,
            )
        }

        fun round(id: String, outcome: StatsOutcome, elapsedMs: Long) =
            PlayedRound(
                targetId = id,
                difficulty = DrawingDifficulty.EASY,
                outcome = outcome,
                elapsedMs = elapsedMs,
                timeLimitMs = LIMIT_MS,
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

private fun SemanticsNode.textLayouts(): List<TextLayoutResult> = children.flatMap { child ->
    val layouts = mutableListOf<TextLayoutResult>()
    child.config.getOrNull(SemanticsActions.GetTextLayoutResult)?.action?.invoke(layouts)
    layouts + child.textLayouts()
}

private val TextLayoutResult.text: String
    get() = layoutInput.text.text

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
    override fun toString() = "${size.name.lowercase()} [$locale]${if (stats.games.isEmpty()) " empty" else ""}"
}

// [isFitting]: no tab may scroll. The Galaxy S25 leaves 360 × 697 dp between the status and three-button navigation
// bars.
private enum class PageSize(val viewport: DpSize, val fontScale: Float = 1f, val isFitting: Boolean = true) {
    SMALL_PHONE(DpSize(width = 320.dp, height = 640.dp), isFitting = false),
    GALAXY_S25(DpSize(width = 360.dp, height = 697.dp)),
    TABLET_PORTRAIT(DpSize(width = 800.dp, height = 1232.dp)),
    TABLET_LANDSCAPE(DpSize(width = 1280.dp, height = 752.dp)),

    // Some dp above the 840 dp breakpoint: ForcedSize rounds to whole pixels, which can land just below it.
    WIDE_BREAKPOINT(DpSize(width = 848.dp, height = 752.dp)),
    WIDE_LARGE_TEXT(DpSize(width = 848.dp, height = 752.dp), fontScale = 2f, isFitting = false),
}
