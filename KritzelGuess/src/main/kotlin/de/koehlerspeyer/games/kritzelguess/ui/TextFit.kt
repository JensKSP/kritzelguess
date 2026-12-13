/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.isSpecified
import androidx.compose.ui.unit.sp
import java.text.BreakIterator
import java.util.Locale
import kotlin.math.floor

/**
 * The width of the widest piece of [texts] that cannot wrap, set in [style]. Text given less room breaks a word in two.
 * Pieces end where the app language allows a line break, so Chinese, Japanese and Korean count single characters.
 */
@Composable
internal fun widestWord(texts: List<String>, style: TextStyle): Dp = wordWidths(texts, style).maxOrNull() ?: 0.dp

/** The width of the widest piece that cannot wrap of each of [texts], set in [style], as [widestWord] measures it. */
@Composable
internal fun wordWidths(texts: List<String>, style: TextStyle): List<Dp> {
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val locale = LocalConfiguration.current.locales[0]
    return remember(texts, style, density, locale, measurer) {
        texts.map { text ->
            val widest =
                text.unbreakablePieces(locale).maxOfOrNull { piece ->
                    measurer.measure(text = piece, style = style, softWrap = false).size.width
                }
            with(density) { (widest ?: 0).toDp() }
        }
    }
}

/**
 * [style], shrunk to whole sp until the widest word of [text] fits [width], but never below [smallest], so that a long
 * word such as a German compound does not break in two. Text whose words all fit keeps [style].
 */
@Composable
internal fun wordFittingStyle(text: String, style: TextStyle, width: Dp, smallest: TextUnit): TextStyle {
    val word = widestWord(listOf(text), style)
    if (word <= width) return style
    val size = maxOf(a = floor(style.fontSize.value * ((width - ROUNDING) / word)), b = smallest.value)
    val ratio = size / style.fontSize.value
    return style.copy(
        fontSize = size.sp,
        lineHeight = if (style.lineHeight.isSpecified) style.lineHeight * ratio else style.lineHeight,
    )
}

/** The width of each of [texts] on one line, set in [style]. */
@Composable
internal fun lineWidths(texts: List<String>, style: TextStyle): List<Dp> {
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    return remember(texts, style, density, measurer) {
        texts.map { with(density) { measurer.measure(text = it, style = style, softWrap = false).size.width.toDp() } }
    }
}

/** The width of the widest of [texts] on one line, set in [style]. */
@Composable
internal fun widestLine(texts: List<String>, style: TextStyle): Dp = lineWidths(texts, style).maxOrNull() ?: 0.dp

/**
 * The narrowest card whose text still reads well: [fixed] for pictures, padding and gaps, beside text [text] wide at
 * the default font size, and never narrower than [words], the widest word it shows. One dp absorbs pixel rounding.
 */
@Composable
internal fun textCellWidth(fixed: Dp, text: Dp, words: Dp = 0.dp): Dp =
    fixed + maxOf(a = text * LocalDensity.current.fontScale, b = words) + ROUNDING

private val ROUNDING = 1.dp

/**
 * The pieces of this text between the places where [locale] allows a line break, without their trailing spaces. Android
 * does not always break after a hyphen, so a hyphenated word such as "Rata-rata" stays one piece.
 */
internal fun String.unbreakablePieces(locale: Locale): List<String> {
    val breaks = BreakIterator.getLineInstance(locale)
    breaks.setText(this)
    val ends = generateSequence(breaks.next()) { breaks.next() }.takeWhile { it != BreakIterator.DONE }.toList()
    val pieces = (listOf(0) + ends).zip(ends) { start, end -> substring(startIndex = start, endIndex = end) }
    return pieces
        .fold(emptyList<String>()) { joined, piece ->
            val last = joined.lastOrNull()
            if (last != null && last.endsWith('-')) joined.dropLast(1) + (last + piece) else joined + piece
        }
        .map { it.trimEnd() }
        .filter { it.isNotEmpty() }
}
