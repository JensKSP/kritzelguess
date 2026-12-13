/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.Measurable
import androidx.compose.ui.layout.MeasureResult
import androidx.compose.ui.layout.MeasureScope
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt

private val WIDE_BADGES_MIN_WIDTH = 720.dp
private val HAT_MAX_WIDTH = 240.dp
private const val HAT_SHARE = .4f
private val HAT_GAP_BESIDE = 32.dp
private val HAT_GAP_ABOVE = 12.dp

// The hat beside the pins on a wide window, sharing its width with them, and centred above them on a narrower one.
// One layout serves both, so a window resized across that width keeps the pins as they are, and with them a
// keyboard's focus on one of them.
@Composable
internal fun HatAndPins(hat: @Composable () -> Unit, pins: @Composable () -> Unit) {
    Layout(contents = listOf(hat, pins), modifier = Modifier.fillMaxWidth()) { (hatParts, pinParts), constraints ->
        if (constraints.maxWidth >= WIDE_BADGES_MIN_WIDTH.roundToPx()) {
            hatBeside(hat = hatParts.single(), pins = pinParts.single(), constraints = constraints)
        } else {
            hatAbove(hat = hatParts.single(), pins = pinParts.single(), constraints = constraints)
        }
    }
}

private fun MeasureScope.hatBeside(hat: Measurable, pins: Measurable, constraints: Constraints): MeasureResult {
    val width = constraints.maxWidth
    val gap = HAT_GAP_BESIDE.roundToPx()
    val hatWidth = ((width - gap) * HAT_SHARE).roundToInt()
    val pinWidth = width - gap - hatWidth
    val free = constraints.copy(minHeight = 0)
    val hatShape = hat.measure(free.copy(minWidth = hatWidth, maxWidth = hatWidth))
    val pinShape = pins.measure(free.copy(minWidth = pinWidth, maxWidth = pinWidth))
    val height =
        maxOf(a = hatShape.height, b = pinShape.height)
            .coerceIn(minimumValue = constraints.minHeight, maximumValue = constraints.maxHeight)
    return layout(width, height) {
        hatShape.placeRelative(x = 0, y = (height - hatShape.height) / 2)
        pinShape.placeRelative(x = hatWidth + gap, y = (height - pinShape.height) / 2)
    }
}

private fun MeasureScope.hatAbove(hat: Measurable, pins: Measurable, constraints: Constraints): MeasureResult {
    val width = constraints.maxWidth
    val gap = HAT_GAP_ABOVE.roundToPx()
    val hatWidth = minOf(a = HAT_MAX_WIDTH.roundToPx(), b = width)
    val free = constraints.copy(minHeight = 0)
    val hatShape = hat.measure(free.copy(minWidth = hatWidth, maxWidth = hatWidth))
    val left =
        if (constraints.hasBoundedHeight) {
            (constraints.maxHeight - hatShape.height - gap).coerceAtLeast(0)
        } else {
            Constraints.Infinity
        }
    val pinShape = pins.measure(free.copy(minWidth = width, maxWidth = width, maxHeight = left))
    val height =
        (hatShape.height + gap + pinShape.height).coerceIn(
            minimumValue = constraints.minHeight,
            maximumValue = constraints.maxHeight,
        )
    return layout(width, height) {
        hatShape.placeRelative(x = (width - hatShape.width) / 2, y = 0)
        pinShape.placeRelative(x = 0, y = hatShape.height + gap)
    }
}
