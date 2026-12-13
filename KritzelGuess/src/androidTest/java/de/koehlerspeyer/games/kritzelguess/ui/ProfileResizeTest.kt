/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.input.InputModeManager
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.DeviceConfigurationOverride
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.FontScale
import androidx.compose.ui.test.ForcedSize
import androidx.compose.ui.test.LayoutDirection
import androidx.compose.ui.test.Locales
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.test.then
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.intl.LocaleList
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import de.koehlerspeyer.games.kritzelguess.game.Badge
import de.koehlerspeyer.games.kritzelguess.openProfileTab
import de.koehlerspeyer.games.kritzelguess.ui.ProfileLayoutTest.Companion.PROFILE
import de.koehlerspeyer.games.kritzelguess.ui.ProfileLayoutTest.Companion.STATS
import de.koehlerspeyer.games.kritzelguess.ui.theme.KritzelGuessTheme
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

/** The profile keeps its place while its window or text size changes, as when a phone turns or a window resizes. */
@OptIn(ExperimentalTestApi::class, ExperimentalComposeUiApi::class)
class ProfileResizeTest {
    @get:Rule val compose = createComposeRule()

    private var size by mutableStateOf(PageSize.S25_LARGE_TEXT.viewport)
    private var fontScale by mutableFloatStateOf(PageSize.S25_LARGE_TEXT.fontScale)
    private var page by mutableIntStateOf(0)
    private var inputModes: InputModeManager? = null
    private var direction by mutableStateOf(LayoutDirection.Ltr)

    // Scrolled down on a phone with large text, in a short tablet window, on a phone held sideways and in a window too
    // short for the header above a tab, then resized until the tab or the page fits in another layout, and back: the
    // tab and its scroll position come back, also when the badges move beside the hat or into fewer columns on the way.
    @Test
    fun scrollSurvivesLayoutSwitch() {
        showPage()
        compose.openProfileTab("statistics")
        keepsScroll("stats_times") {
            size = PageSize.TABLET_LANDSCAPE.viewport
            fontScale = 1f
            compose.onNodeWithTag("profile_hat").assertDoesNotExist()
            size = PageSize.S25_LARGE_TEXT.viewport
            fontScale = PageSize.S25_LARGE_TEXT.fontScale
        }
        size = SHORT_TABLET
        fontScale = 1f
        compose.openProfileTab("badges")
        keepsScroll(LAST_BADGE) {
            size = DpSize(width = 960.dp, height = 700.dp)
            compose.onNodeWithTag("profile_hat").assertIsDisplayed()
            size = SHORT_TABLET
        }
        // A fresh page, which opens on the badges.
        page++
        size = S25_SIDEWAYS
        keepsScroll(LAST_BADGE) {
            size = PageSize.GALAXY_S25.viewport
            compose.onNodeWithTag(LAST_BADGE).assertIsDisplayed()
            size = S25_SIDEWAYS
        }
        // Here the whole page scrolls as well, until a taller window fits the header and the tab.
        page++
        size = PageSize.TINY_LARGE_TEXT.viewport
        fontScale = PageSize.TINY_LARGE_TEXT.fontScale
        compose.onNodeWithTag("profile_content").performScrollTo()
        keepsScroll(LAST_BADGE) {
            size = PageSize.S25_LARGE_TEXT.viewport
            compose.waitForIdle()
            size = PageSize.TINY_LARGE_TEXT.viewport
        }
    }

    // A pin focused from a keyboard keeps the focus when the window narrows by a column and the pins move to other
    // rows,
    // so Enter still opens that badge: Easy expert, first in the second row of six, moves into a row of five. So too
    // when the window widens until the hat stands beside the pins, and narrows again until it stands above them.
    @Test
    fun badgeFocusSurvivesReflow() {
        size = DpSize(width = 400.dp, height = 700.dp)
        fontScale = 1f
        showPage()
        val badge = "badge_${Badge.EASY_EXPERT.name.lowercase()}"
        compose.runOnIdle { inputModes?.requestInputMode(InputMode.Keyboard) }
        compose.onNodeWithTag(badge).requestFocus().assertIsFocused()
        listOf(340.dp to false, 960.dp to true, 400.dp to false).forEach { (width, isBeside) ->
            size = DpSize(width = width, height = 700.dp)
            compose.onNodeWithTag(badge).assertIsFocused()
            val hat = compose.onNodeWithTag("profile_hat").fetchSemanticsNode().boundsInRoot
            val pin = compose.onNodeWithTag(badge).fetchSemanticsNode().boundsInRoot
            val where = if (isBeside) "beside" else "above"
            assertTrue(
                "at $width the hat stands $where the pins",
                if (isBeside) hat.right <= pin.left else hat.bottom <= pin.top,
            )
        }
    }

    // With very large text the tabs scroll sideways, each as wide as its name, so the neighbours of a short one show
    // beside it, and a page opens with the tab of its badges in view, also from right to left. Statistics, chosen and
    // focused from a keyboard in a window wide enough for every tab, keeps the focus while the window narrows until the
    // tabs scroll and beyond, and stays in view without scrolling to it again.
    @Test
    fun selectedTabStaysInView() {
        fontScale = 2f
        showPage(locale = "de")
        LayoutDirection.entries.forEach { layout ->
            direction = layout
            size = DpSize(width = 400.dp, height = 700.dp)
            page++
            compose.waitForIdle()
            assertTrue("[$layout] the tabs do not scroll sideways", sidewaysRange() > 0f)
            assertInView(tag = "profile_tab_badges", where = "[$layout]")
            tabsFitTheirNames(where = "[$layout]")
            size = DpSize(width = 960.dp, height = 700.dp)
            assertTrue("[$layout] the tabs scroll sideways in a wide window", sidewaysRange() == 0f)
            compose.openProfileTab("statistics")
            compose.runOnIdle { inputModes?.requestInputMode(InputMode.Keyboard) }
            compose.onNodeWithTag(STATISTICS_TAB).requestFocus().assertIsFocused()
            listOf(400.dp, 220.dp).forEach { width ->
                size = DpSize(width = width, height = 700.dp)
                compose.onNodeWithTag(STATISTICS_TAB).assertIsFocused()
                assertInView(tag = STATISTICS_TAB, where = "[$layout $width]")
            }
        }
    }

    // Each tab is no wider than its name and Material's padding.
    private fun tabsFitTheirNames(where: String) {
        val padding = with(compose.density) { TAB_PADDING.toPx() } * 2
        ProfileTab.entries.forEach { tab ->
            val node = compose.onNodeWithTag("profile_tab_${tab.name.lowercase()}").fetchSemanticsNode()
            val name = compose.onNodeWithTag(node.tag(), useUnmergedTree = true).fetchSemanticsNode().nameWidth()
            assertTrue(
                "$where ${node.tag()} is ${node.size.width} px wide for a name of $name px",
                node.size.width <= name + padding + TOLERANCE,
            )
        }
    }

    private fun assertInView(tag: String, where: String) {
        val tab = compose.onNodeWithTag(tag).fetchSemanticsNode().span()
        val window = compose.onNodeWithTag("profile_page").fetchSemanticsNode().span()
        assertTrue(
            "$where $tag spans $tab, the window $window",
            tab.start >= window.start - TOLERANCE && tab.endInclusive <= window.endInclusive + TOLERANCE,
        )
    }

    // The profile at the size and text size above, in locale when given, anew whenever page changes.
    private fun showPage(locale: String? = null) {
        compose.setContent {
            val window =
                DeviceConfigurationOverride.ForcedSize(size) then DeviceConfigurationOverride.FontScale(fontScale)
            val language =
                if (locale == null) window else window then DeviceConfigurationOverride.Locales(LocaleList(locale))
            // After the language, which sets the direction of its own script.
            DeviceConfigurationOverride(language then DeviceConfigurationOverride.LayoutDirection(direction)) {
                KritzelGuessTheme {
                    inputModes = LocalInputModeManager.current
                    key(page) { ProfileScreen(profile = PROFILE, stats = STATS, onSave = { false }, onBack = {}) }
                }
            }
        }
    }

    // The node starts out of view; scrolled into view, it is still in view after the window changes in resize.
    private fun keepsScroll(tag: String, resize: () -> Unit) {
        compose.onNodeWithTag(tag).assertIsNotDisplayed()
        compose.onNodeWithTag(tag).performScrollTo().assertIsDisplayed()
        resize()
        compose.onNodeWithTag(tag).assertIsDisplayed()
    }

    private fun sidewaysRange(): Float {
        val axis = SemanticsProperties.HorizontalScrollAxisRange
        return compose.onAllNodes(SemanticsMatcher.keyIsDefined(axis)).fetchSemanticsNodes().maxOfOrNull {
            it.config[axis].maxValue()
        } ?: 0f
    }

    // The widest of the texts in a node, in pixels.
    private fun SemanticsNode.nameWidth(): Int {
        val layouts = mutableListOf<TextLayoutResult>()
        fun collect(node: SemanticsNode) {
            node.config.getOrNull(SemanticsActions.GetTextLayoutResult)?.action?.invoke(layouts)
            node.children.forEach(::collect)
        }
        collect(this)
        return layouts.maxOf { it.size.width }
    }

    private fun SemanticsNode.tag(): String = config[SemanticsProperties.TestTag]

    // Left to right in the window, also where a scrolling parent hides part of the node.
    private fun SemanticsNode.span(): ClosedFloatingPointRange<Float> = positionInRoot.x..positionInRoot.x + size.width

    private companion object {
        const val TOLERANCE = 1f

        // Material's padding on each side of a tab's name.
        val TAB_PADDING = 16.dp
        const val STATISTICS_TAB = "profile_tab_statistics"
        val SHORT_TABLET = DpSize(width = 624.dp, height = 430.dp)
        val S25_SIDEWAYS =
            DpSize(width = PageSize.GALAXY_S25.viewport.height, height = PageSize.GALAXY_S25.viewport.width)
        val LAST_BADGE = "badge_${Badge.entries.last { !it.isLevelled }.name.lowercase()}"
    }
}
