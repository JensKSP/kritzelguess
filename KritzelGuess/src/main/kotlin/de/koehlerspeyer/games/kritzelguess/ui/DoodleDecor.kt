/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.Hyphens
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import de.koehlerspeyer.games.kritzelguess.ui.theme.Himmelblau
import de.koehlerspeyer.games.kritzelguess.ui.theme.LocalDoodlePalette
import de.koehlerspeyer.games.kritzelguess.ui.theme.RautenWeiss

private const val RAUTE_ASPECT = 1.6f
private const val MARKER_THICKNESS = 0.22f
private const val MARKER_BASELINE = 0.8f
private const val MARKER_INSET = 0.03f
private const val MARKER_LIFT = 0.5f
private val RAUTEN_BAND_HEIGHT = 16.dp
private val RAUTEN_BAND_RULE = 2.dp

/**
 * Lets long object names such as "Geburtstagstorte" break between syllables instead of mid-letter when a large prompt
 * needs two lines.
 */
internal fun TextStyle.syllableBreaks(): TextStyle = copy(hyphens = Hyphens.Auto, lineBreak = LineBreak.Heading)

private const val LARGE_TEXT = 1.2f

/** Breaks a phrase between its words. Only large text may have to break a long word, at a syllable. */
@Composable
internal fun TextStyle.phraseBreaks(): TextStyle =
    if (LocalDensity.current.fontScale > LARGE_TEXT) syllableBreaks() else copy(lineBreak = LineBreak.Heading)

/** The comic outline every sticker-style card shares: ink on paper, chalk on the slate. */
@Composable
@ReadOnlyComposable
internal fun inkBorder(width: Dp = 2.dp): BorderStroke = BorderStroke(width, LocalDoodlePalette.current.outline)

/**
 * Draws a solid offset copy of [shape] behind the content, like a cut-out sticker on the page. It paints outside the
 * bounds without changing layout, so parents must leave room for [offset].
 */
internal fun Modifier.comicShadow(shape: Shape, color: Color, offset: Dp = 4.dp, visible: Boolean = true): Modifier =
    if (!visible) {
        this
    } else {
        drawBehind {
            val shift = offset.toPx()
            translate(left = shift, top = shift) {
                drawOutline(shape.createOutline(size, layoutDirection, this), color)
            }
        }
    }

/** A thick mustard marker swoosh behind a headline, slightly rising like a hasty highlight. */
internal fun Modifier.markerUnderline(color: Color): Modifier = drawBehind {
    val thickness = size.height * MARKER_THICKNESS
    val baseline = size.height * MARKER_BASELINE
    val swoosh =
        Path().apply {
            moveTo(x = size.width * MARKER_INSET, y = baseline)
            quadraticTo(
                x1 = size.width / 2,
                y1 = baseline + thickness * MARKER_LIFT,
                x2 = size.width * (1 - MARKER_INSET),
                y2 = baseline - thickness * MARKER_LIFT,
            )
        }
    drawPath(swoosh, color, style = Stroke(width = thickness, cap = StrokeCap.Round))
}

/** One row of white-blue Bavarian lozenges with an outline rule underneath, used as a card's top edge. */
@Composable
internal fun RautenBand(modifier: Modifier = Modifier) {
    val rule = LocalDoodlePalette.current.outline
    Canvas(modifier.fillMaxWidth().height(RAUTEN_BAND_HEIGHT + RAUTEN_BAND_RULE)) {
        val ruleWidth = RAUTEN_BAND_RULE.toPx()
        val height = size.height - ruleWidth
        val width = height * RAUTE_ASPECT
        drawRect(RautenWeiss)
        val lozenges = Path()
        var center = 0f
        while (center - width / 2 < size.width) {
            lozenges.moveTo(x = center - width / 2, y = height / 2)
            lozenges.lineTo(x = center, y = 0f)
            lozenges.lineTo(x = center + width / 2, y = height / 2)
            lozenges.lineTo(x = center, y = height)
            lozenges.close()
            center += width
        }
        drawPath(lozenges, Himmelblau)
        drawLine(
            color = rule,
            start = Offset(x = 0f, y = height + ruleWidth / 2),
            end = Offset(x = size.width, y = height + ruleWidth / 2),
            strokeWidth = ruleWidth,
        )
    }
}
