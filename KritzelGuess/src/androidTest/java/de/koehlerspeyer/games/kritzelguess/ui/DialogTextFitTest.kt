/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui

import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.res.stringResource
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
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.then
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.intl.LocaleList
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.toSize
import androidx.test.platform.app.InstrumentationRegistry
import de.koehlerspeyer.games.kritzelguess.R
import de.koehlerspeyer.games.kritzelguess.game.Badge
import de.koehlerspeyer.games.kritzelguess.game.StatsFilter
import de.koehlerspeyer.games.kritzelguess.ui.theme.KritzelGuessTheme
import java.text.BreakIterator
import java.util.Locale
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalTestApi::class)
class DialogTextFitTest {
    @get:Rule val compose = createComposeRule()

    private val locales by lazy {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        context.resources.getStringArray(R.array.supported_language_tags).toList()
    }
    private var locale by mutableStateOf("en")
    private var fontScale by mutableFloatStateOf(1f)
    private var chipText = TextStyle.Default

    // Badge names head their dialog in large type. On a narrow phone with large text the longest compounds, such as
    // German "Sammelleidenschaft", no longer fit a line; the heading shrinks rather than break them, at every larger
    // text size Android offers, which do not all grow evenly.
    @Test
    fun badgeNamesKeepTheirWords() {
        var badge by mutableStateOf(Badge.entries.first())
        showCard {
            DialogLayout(
                isShort = false,
                title = stringResource(badge.title),
                parts = DialogParts(alignment = Alignment.CenterHorizontally, isHeadingScrolling = true),
                icon = null,
            ) {}
        }
        val problems = inEveryTextSize {
            Badge.entries.flatMap { shown ->
                compose.runOnIdle { badge = shown }
                brokenWords().map { "${shown.name}: $it" }
            }
        }
        assertTrue(problems.joinToString(separator = "\n", prefix = "\n"), problems.isEmpty())
    }

    // The statistics filters as chips in their dialog: a long name such as German "Punktechallenge" shrinks rather than
    // break, only as far as its longest word needs, and stays inside its chip. No other text there breaks a word.
    @Test
    fun filterChoicesKeepTheirWords() {
        showCard {
            chipText = MaterialTheme.typography.labelLarge
            DialogLayout(
                isShort = false,
                title = stringResource(R.string.stats_filters),
                parts = DialogParts(),
                icon = null,
            ) {
                FilterChoices(StatsFilter(), onFilter = {})
            }
        }
        val problems = inEveryTextSize { brokenWords() + chipNameProblems() }
        assertTrue(problems.joinToString(separator = "\n", prefix = "\n"), problems.isEmpty())
    }

    // Each chip's name that reaches outside its chip, or that shrank although every word would fit one size larger.
    private fun chipNameProblems(): List<String> {
        val chips = compose.onAllNodes(FILTER_CHIP, useUnmergedTree = true).fetchSemanticsNodes()
        return chips.flatMap { chip ->
            chip.texts().mapNotNull { (node, layout) ->
                val name = layout.layoutInput.text.text
                when {
                    !chip.span().contains(node.span()) || layout.isWider() -> "$name: outside its chip"
                    fitsLarger(layout) -> "$name: smaller than its words need"
                    else -> null
                }
            }
        }
    }

    // Whether every word of the text would fit its width at the next whole sp, up to the chips' own size.
    private fun fitsLarger(layout: TextLayoutResult): Boolean {
        val input = layout.layoutInput
        val larger = input.style.fontSize.value.toInt() + 1
        if (larger > chipText.fontSize.value) return false
        val measurer =
            TextMeasurer(
                defaultFontFamilyResolver = input.fontFamilyResolver,
                defaultLocaleList = LocaleList(locale),
                defaultDensity = input.density,
                defaultLayoutDirection = input.layoutDirection,
            )
        val style = input.style.copy(fontSize = larger.sp)
        return input.text.text.unbreakablePieces(Locale.forLanguageTag(locale)).all { piece ->
            measurer.measure(text = piece, style = style, softWrap = false).size.width < input.constraints.maxWidth
        }
    }

    // Whether the text was laid out without the width it got, or a line is wider than that width, with a pixel to spare
    // for rounding. Not the paragraph's own overflow, which text in these layouts reports even where it fits.
    private fun TextLayoutResult.isWider(): Boolean {
        val room = layoutInput.constraints
        return !room.hasBoundedWidth ||
            (0 until lineCount).any { getLineRight(it) - getLineLeft(it) > room.maxWidth + 1 }
    }

    // The node and its descendants that hold text, each with its layout.
    private fun SemanticsNode.texts(): List<Pair<SemanticsNode, TextLayoutResult>> {
        val layouts = mutableListOf<TextLayoutResult>()
        config.getOrNull(SemanticsActions.GetTextLayoutResult)?.action?.invoke(layouts)
        return layouts.map { this to it } + children.flatMap { it.texts() }
    }

    // Where the node lies, unclipped, with a pixel to spare for rounding.
    private fun SemanticsNode.span(): Rect = Rect(offset = positionInRoot, size = size.toSize()).inflate(delta = 1f)

    private fun Rect.contains(other: Rect): Boolean =
        left <= other.left && top <= other.top && other.right <= right && other.bottom <= bottom

    // A dialog's card on its own, like DialogLayoutFocusTest shows it, because a dialog window takes the device's size.
    private fun showCard(content: @Composable ColumnScope.() -> Unit) {
        compose.setContent {
            DeviceConfigurationOverride(
                DeviceConfigurationOverride.ForcedSize(NARROW_PHONE) then
                    DeviceConfigurationOverride.FontScale(fontScale) then
                    DeviceConfigurationOverride.Locales(LocaleList(locale)),
            ) {
                KritzelGuessTheme { StickerCard(Modifier.width(DIALOG_WIDTH), content = content) }
            }
        }
    }

    // The problems that check finds at every larger text size in every language, each named with both.
    private fun inEveryTextSize(check: () -> List<String>): List<String> = LARGE_TEXT.flatMap { scale ->
        locales.flatMap { tag ->
            compose.runOnIdle {
                fontScale = scale
                locale = tag
            }
            check().map { "$scale $tag $it" }
        }
    }

    // Each text up to the end of a line that breaks inside a word.
    private fun brokenWords(): List<String> {
        val breaks = BreakIterator.getLineInstance(Locale.forLanguageTag(locale))
        val action = SemanticsActions.GetTextLayoutResult
        val layouts = mutableListOf<TextLayoutResult>()
        compose
            .onAllNodes(SemanticsMatcher.keyIsDefined(action), useUnmergedTree = true)
            .fetchSemanticsNodes()
            .forEach {
                it.config[action].action?.invoke(layouts)
            }
        return layouts.mapNotNull { layout ->
            val text = layout.layoutInput.text.text
            breaks.setText(text)
            val end =
                (0 until layout.lineCount - 1).map { layout.getLineEnd(it) }.firstOrNull { !breaks.isBoundary(it) }
            end?.let { text.substring(startIndex = 0, endIndex = it) }
        }
    }

    private companion object {
        val NARROW_PHONE = DpSize(width = 320.dp, height = 640.dp)
        val LARGE_TEXT = listOf(1.15f, 1.3f, 1.5f, 1.8f, 2f)

        // Material dialogs are at least this wide, about what a 320 dp phone leaves a dialog.
        val DIALOG_WIDTH = 280.dp

        // The filters dialog's chips, by their tags.
        val FILTER_CHIP =
            SemanticsMatcher("is a filter chip") { node ->
                val tag = node.config.getOrNull(SemanticsProperties.TestTag).orEmpty()
                listOf("stats_mode_", "stats_format_", "stats_difficulty_").any { tag.startsWith(it) }
            }
    }
}
