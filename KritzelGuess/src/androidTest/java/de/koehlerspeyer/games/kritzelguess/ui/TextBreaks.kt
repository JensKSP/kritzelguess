/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteractionsProvider
import androidx.compose.ui.text.TextLayoutResult
import java.text.BreakIterator
import java.util.Locale

/** Each text shown, up to the end of a line that breaks inside a word where [locale] allows no line break. */
internal fun SemanticsNodeInteractionsProvider.brokenWords(locale: Locale): List<String> =
    textLayouts().mapNotNull { it.brokenWord(locale) }

/** This text up to the end of a line that breaks inside a word where [locale] allows no line break. */
internal fun TextLayoutResult.brokenWord(locale: Locale): String? {
    val text = layoutInput.text.text
    val breaks = BreakIterator.getLineInstance(locale).apply { setText(text) }
    val end = (0 until lineCount - 1).map { getLineEnd(it) }.firstOrNull { !breaks.isBoundary(it) }
    return end?.let { text.substring(startIndex = 0, endIndex = it) }
}

/** The layout of each text shown whose own node matches [matcher]. */
internal fun SemanticsNodeInteractionsProvider.textLayouts(
    matcher: SemanticsMatcher = SemanticsMatcher("any node") { true },
): List<TextLayoutResult> {
    val action = SemanticsActions.GetTextLayoutResult
    val layouts = mutableListOf<TextLayoutResult>()
    onAllNodes(SemanticsMatcher.keyIsDefined(action) and matcher, useUnmergedTree = true)
        .fetchSemanticsNodes()
        .forEach {
            it.config[action].action?.invoke(layouts)
        }
    return layouts
}

// Line widths, not the paragraph's: a tab in a scrolling row is laid out without a width limit. A pixel absorbs
// rounding.
private const val LINE_TOLERANCE = 1f

/** Whether this text misses lines or runs past its own width. */
internal fun TextLayoutResult.isCut(): Boolean =
    multiParagraph.didExceedMaxLines ||
        (0 until lineCount).any { line -> getLineRight(line) - getLineLeft(line) > size.width + LINE_TOLERANCE }
