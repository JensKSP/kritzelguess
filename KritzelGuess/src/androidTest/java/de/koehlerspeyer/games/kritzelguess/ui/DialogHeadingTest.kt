/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui

import androidx.compose.foundation.layout.width
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.DeviceConfigurationOverride
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.FontScale
import androidx.compose.ui.test.ForcedSize
import androidx.compose.ui.test.Locales
import androidx.compose.ui.test.isHeading
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.then
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.intl.LocaleList
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.test.platform.app.InstrumentationRegistry
import de.koehlerspeyer.games.kritzelguess.R
import de.koehlerspeyer.games.kritzelguess.game.Badge
import de.koehlerspeyer.games.kritzelguess.ui.theme.KritzelGuessTheme
import java.text.BreakIterator
import java.util.Locale
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalTestApi::class)
class DialogHeadingTest {
    @get:Rule val compose = createComposeRule()

    // Badge names head their dialog in large type. On a narrow phone with large text the longest compounds, such as
    // German "Sammelleidenschaft", no longer fit a line; the heading shrinks rather than break them, at every larger
    // text size Android offers, which do not all grow evenly. The dialog's layout is shown on its own, like
    // DialogLayoutFocusTest does, because a dialog window takes the device's size.
    @Test
    fun badgeNamesKeepTheirWords() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val locales = context.resources.getStringArray(R.array.supported_language_tags).toList()
        var locale by mutableStateOf(locales.first())
        var badge by mutableStateOf(Badge.entries.first())
        var fontScale by mutableFloatStateOf(LARGE_TEXT.first())
        compose.setContent {
            DeviceConfigurationOverride(
                DeviceConfigurationOverride.ForcedSize(NARROW_PHONE) then
                    DeviceConfigurationOverride.FontScale(fontScale) then
                    DeviceConfigurationOverride.Locales(LocaleList(locale)),
            ) {
                KritzelGuessTheme {
                    StickerCard(Modifier.width(DIALOG_WIDTH)) {
                        DialogLayout(
                            isShort = false,
                            title = stringResource(badge.title),
                            parts = DialogParts(alignment = Alignment.CenterHorizontally, isHeadingScrolling = true),
                            icon = null,
                        ) {}
                    }
                }
            }
        }
        val problems = LARGE_TEXT.flatMap { scale ->
            locales.flatMap { tag ->
                Badge.entries.mapNotNull { shown ->
                    compose.runOnIdle {
                        fontScale = scale
                        locale = tag
                        badge = shown
                    }
                    brokenWord(Locale.forLanguageTag(tag))?.let { "$scale $tag ${shown.name}: $it" }
                }
            }
        }
        assertTrue(problems.joinToString(separator = "\n", prefix = "\n"), problems.isEmpty())
    }

    // The heading up to the end of a line that breaks inside a word, or null when every line ends between words.
    private fun brokenWord(locale: Locale): String? {
        val node = compose.onNode(isHeading()).fetchSemanticsNode()
        val layouts = mutableListOf<TextLayoutResult>()
        node.config[SemanticsActions.GetTextLayoutResult].action?.invoke(layouts)
        val layout = layouts.single()
        val text = layout.layoutInput.text.text
        val breaks = BreakIterator.getLineInstance(locale).apply { setText(text) }
        val ends = (0 until layout.lineCount - 1).map { layout.getLineEnd(it) }
        return ends.firstOrNull { !breaks.isBoundary(it) }?.let { text.substring(startIndex = 0, endIndex = it) }
    }

    private companion object {
        val NARROW_PHONE = DpSize(width = 320.dp, height = 640.dp)
        val LARGE_TEXT = listOf(1.15f, 1.3f, 1.5f, 1.8f, 2f)

        // Material dialogs are at least this wide, about what a 320 dp phone leaves a dialog.
        val DIALOG_WIDTH = 280.dp
    }
}
