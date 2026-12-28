/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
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
import androidx.compose.ui.layout.Placeable
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt

private val WIDE_BADGES_MIN_WIDTH = 720.dp
private val HAT_MAX_WIDTH = 240.dp

// A hat without pins leaves more room for the note under it, so everything fits on a phone.
private val BARE_HAT_MAX_WIDTH = 184.dp
private const val HAT_SHARE = .4f
private val HAT_GAP_BESIDE = 32.dp
private val HAT_GAP_ABOVE = 12.dp
private val NOTE_GAP = 4.dp

// The hat beside the pins on a wide window, sharing its width with them, and centred above them on a narrower one.
// One layout serves both, so a window resized across that width keeps the pins as they are, and with them a
// keyboard's focus on one of them. The [note] under the hat, if any, is as wide as the hat beside the pins and as wide
// as the pins below a hat above them: there the hat's width alone would wrap it over more lines than a phone has room
// for.
@Composable
internal fun HatAndPins(hat: @Composable () -> Unit, note: @Composable () -> Unit, pins: @Composable () -> Unit) {
    Layout(contents = listOf(hat, note, pins), modifier = Modifier.fillMaxWidth()) {
        (hatParts, noteParts, pinParts),
        constraints ->
        val shapes = HatShapes(hat = hatParts.single(), note = noteParts.singleOrNull(), pins = pinParts.single())
        if (constraints.maxWidth >= WIDE_BADGES_MIN_WIDTH.roundToPx()) {
            hatBeside(shapes, constraints)
        } else {
            hatAbove(shapes, constraints)
        }
    }
}

private data class HatShapes(val hat: Measurable, val note: Measurable?, val pins: Measurable)

// The hat with the note under it.
private class HatColumn(val hat: Placeable, val note: Placeable?, val gap: Int) {
    val height = hat.height + (note?.let { gap + it.height } ?: 0)

    // Each centred in the first [span] pixels of the row.
    fun Placeable.PlacementScope.place(span: Int, y: Int) {
        hat.placeRelative(x = (span - hat.width) / 2, y = y)
        note?.placeRelative(x = (span - note.width) / 2, y = y + hat.height + gap)
    }
}

private fun MeasureScope.hatColumn(shapes: HatShapes, free: Constraints, hatWidth: Int, noteWidth: Int) =
    HatColumn(
        hat = shapes.hat.measure(free.copy(minWidth = hatWidth, maxWidth = hatWidth)),
        note = shapes.note?.measure(free.copy(minWidth = 0, maxWidth = noteWidth)),
        gap = NOTE_GAP.roundToPx(),
    )

private fun MeasureScope.hatBeside(shapes: HatShapes, constraints: Constraints): MeasureResult {
    val width = constraints.maxWidth
    val gap = HAT_GAP_BESIDE.roundToPx()
    val hatWidth = ((width - gap) * HAT_SHARE).roundToInt()
    val pinWidth = width - gap - hatWidth
    val free = constraints.copy(minHeight = 0)
    val column = hatColumn(shapes = shapes, free = free, hatWidth = hatWidth, noteWidth = hatWidth)
    val pinShape = shapes.pins.measure(free.copy(minWidth = pinWidth, maxWidth = pinWidth))
    val height =
        maxOf(a = column.height, b = pinShape.height)
            .coerceIn(minimumValue = constraints.minHeight, maximumValue = constraints.maxHeight)
    return layout(width, height) {
        with(column) { place(span = hatWidth, y = (height - column.height) / 2) }
        pinShape.placeRelative(x = hatWidth + gap, y = (height - pinShape.height) / 2)
    }
}

private fun MeasureScope.hatAbove(shapes: HatShapes, constraints: Constraints): MeasureResult {
    val width = constraints.maxWidth
    val gap = HAT_GAP_ABOVE.roundToPx()
    val widest = if (shapes.note == null) HAT_MAX_WIDTH else BARE_HAT_MAX_WIDTH
    val hatWidth = minOf(a = widest.roundToPx(), b = width)
    val free = constraints.copy(minHeight = 0)
    val column = hatColumn(shapes = shapes, free = free, hatWidth = hatWidth, noteWidth = width)
    val left =
        if (constraints.hasBoundedHeight) {
            (constraints.maxHeight - column.height - gap).coerceAtLeast(0)
        } else {
            Constraints.Infinity
        }
    val pinShape = shapes.pins.measure(free.copy(minWidth = width, maxWidth = width, maxHeight = left))
    val height =
        (column.height + gap + pinShape.height).coerceIn(
            minimumValue = constraints.minHeight,
            maximumValue = constraints.maxHeight,
        )
    return layout(width, height) {
        with(column) { place(span = width, y = 0) }
        pinShape.placeRelative(x = 0, y = column.height + gap)
    }
}
