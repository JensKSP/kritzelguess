/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.drawing

/** How a drawing sits in the rectangle that a picture reserves for it. */
internal enum class InkAnchor {
    /** Animals, vehicles and buildings stand on the lower edge, however tall they are drawn. */
    Ground,

    /** Kites, suns and butterflies float in the middle. */
    Center,
}

/**
 * The rules for shrinking a drawing into a picture. [minLineWidth] keeps the lines of a large drawing visible.
 * [maxScale] limits how far a tiny drawing grows, so a scribble stays a scribble and does not become a blob.
 */
internal data class InkFit(val minLineWidth: Float, val maxScale: Float, val anchor: InkAnchor = InkAnchor.Ground)

/** Maps the paper's coordinates and brush to the picture. It only scales and moves, it never turns or stretches. */
internal class PlacedInk(
    val scale: Float,
    val offsetX: Float,
    val offsetY: Float,
    val minLineWidth: Float,
) {
    fun mapX(paperX: Float) = paperX * scale + offsetX

    fun mapY(paperY: Float) = paperY * scale + offsetY

    fun lineWidth(brushWidth: Float) = maxOf(a = brushWidth * scale, b = minLineWidth)

    /** The outer edges of the ink on screen, including its line width. */
    fun inkBounds(strokes: List<Stroke>): DrawingBounds = outerBounds(strokes = strokes, ink = this)
}

/** Fits the outer ink edges of [strokes] into [place], or returns null for an empty drawing. */
internal fun placeInk(strokes: List<Stroke>, place: DrawingBounds, fit: InkFit): PlacedInk? {
    val points = strokes.flatMap { it.points }
    if (points.isEmpty()) return null
    val room =
        InkRoom(
            brush = strokes.filter { it.points.isNotEmpty() }.maxOf { it.width }.coerceAtLeast(0f),
            // A place smaller than the thinnest line still gets a dot that fits.
            minLineWidth = minOf(a = fit.minLineWidth, b = place.width, c = place.height),
        )
    val scale =
        minOf(
            a = fit.maxScale,
            b = room.scale(available = place.width, span = points.maxOf { it.x } - points.minOf { it.x }),
            c = room.scale(available = place.height, span = points.maxOf { it.y } - points.minOf { it.y }),
        )
    val unplaced = PlacedInk(scale = scale, offsetX = 0f, offsetY = 0f, minLineWidth = room.minLineWidth)
    val ink = unplaced.inkBounds(strokes)
    return PlacedInk(
        scale = scale,
        offsetX = (place.left + place.right - ink.left - ink.right) / 2,
        offsetY =
            when (fit.anchor) {
                InkAnchor.Ground -> place.bottom - ink.bottom
                InkAnchor.Center -> (place.top + place.bottom - ink.top - ink.bottom) / 2
            },
        minLineWidth = room.minLineWidth,
    )
}

private class InkRoom(private val brush: Float, val minLineWidth: Float) {
    /** The largest scale at which [span] and the line around it fit into [available]. */
    fun scale(available: Float, span: Float): Float {
        val withBrush = if (span + brush > 0f) available / (span + brush) else Float.POSITIVE_INFINITY
        return when {
            brush * withBrush >= minLineWidth -> withBrush
            // The line no longer shrinks with the drawing, so it takes a fixed share of the space.
            span > 0f -> (available - minLineWidth) / span
            else -> Float.POSITIVE_INFINITY
        }
    }
}

private fun outerBounds(strokes: List<Stroke>, ink: PlacedInk): DrawingBounds {
    val drawn = strokes.filter { it.points.isNotEmpty() }
    return DrawingBounds(
        left = drawn.minOf { stroke -> ink.mapX(stroke.points.minOf { it.x }) - ink.lineWidth(stroke.width) / 2 },
        top = drawn.minOf { stroke -> ink.mapY(stroke.points.minOf { it.y }) - ink.lineWidth(stroke.width) / 2 },
        right = drawn.maxOf { stroke -> ink.mapX(stroke.points.maxOf { it.x }) + ink.lineWidth(stroke.width) / 2 },
        bottom = drawn.maxOf { stroke -> ink.mapY(stroke.points.maxOf { it.y }) + ink.lineWidth(stroke.width) / 2 },
    )
}
