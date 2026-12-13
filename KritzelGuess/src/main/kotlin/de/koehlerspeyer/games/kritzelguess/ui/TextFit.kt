/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui

import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.text.modifiers.TextAutoSizeLayoutScope
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.isSpecified
import androidx.compose.ui.unit.sp
import java.text.BreakIterator
import java.util.Locale
import java.util.Objects
import kotlin.math.ceil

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
 * [style] at the largest size in whole sp, down to [smallest], at which every word of [text] fits [width], so that a
 * long word such as a German compound does not break in two. Each size is measured, as large text does not grow evenly
 * with the size. Text whose words all fit keeps [style]; where none fits even then, the text takes [smallest].
 */
@Composable
internal fun wordFittingStyle(text: String, style: TextStyle, width: Dp, smallest: TextUnit): TextStyle {
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val locale = LocalConfiguration.current.locales[0]
    return remember(text, style, width, smallest, measurer, density, locale) {
        val pieces = text.unbreakablePieces(locale)
        val room = with(density) { width.roundToPx() }
        val sizes = (style.fontSize.value.toInt() downTo ceil(smallest.value).toInt()).map { it.sp }
        val size =
            sizes.firstOrNull { size ->
                val sized = style.copy(fontSize = size)
                pieces.all { piece ->
                    measurer.measure(text = piece, style = sized, softWrap = false).size.width <= room
                }
            } ?: smallest
        val ratio = size.value / style.fontSize.value
        if (size == style.fontSize) {
            style
        } else {
            style.copy(
                fontSize = size,
                lineHeight = if (style.lineHeight.isSpecified) style.lineHeight * ratio else style.lineHeight,
            )
        }
    }
}

/**
 * Sizes text at the largest size in whole sp, from [largest] down to 10 sp, at which every word fits the width the text
 * gets, so a long word such as a German compound does not break in two. Words end where [locale] allows a line break.
 */
internal class WordFittingSize(private val largest: TextUnit, private val locale: Locale) : TextAutoSize {
    override fun TextAutoSizeLayoutScope.getFontSize(constraints: Constraints, text: AnnotatedString): TextUnit {
        val pieces = text.text.unbreakablePieces(locale).map { AnnotatedString(it) }
        val sizes = (largest.value.toInt() downTo CHIP_LABEL_MIN_SIZE.value.toInt()).map { it.sp }
        return sizes.firstOrNull { size ->
            pieces.all { performLayout(Constraints(), it, size).size.width <= constraints.maxWidth }
        } ?: CHIP_LABEL_MIN_SIZE
    }

    override fun equals(other: Any?): Boolean =
        other is WordFittingSize && other.largest == largest && other.locale == locale

    override fun hashCode(): Int = Objects.hash(largest, locale)
}

/** A [WordFittingSize] for a chip's name, in the app language. */
@Composable
internal fun rememberWordFittingSize(): TextAutoSize {
    val largest = MaterialTheme.typography.labelLarge.fontSize
    val locale = LocalConfiguration.current.locales[0]
    return remember(largest, locale) { WordFittingSize(largest, locale) }
}

private val CHIP_LABEL_MIN_SIZE = 10.sp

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
