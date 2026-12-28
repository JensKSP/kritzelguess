/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.drawing

/**
 * The part of the paper that a screen of [width] by [height] shows when a drawing comes back to it. The drawing stays
 * where it was drawn if all of it is in the [free] part of the screen there. Otherwise it moves, and shrinks if it has
 * to, only as far as it needs to.
 */
internal fun visiblePaper(strokes: List<Stroke>, width: Float, height: Float, free: DrawingBounds): DrawingBounds {
    val blank = DrawingBounds()
    if (strokes.all { it.points.isEmpty() }) return blank
    val view = ViewportTransform(screenWidth = width, screenHeight = height, bounds = blank)
    val ink =
        PlacedInk(scale = view.scale, offsetX = view.offsetX, offsetY = view.offsetY, minLineWidth = 0f)
            .inkBounds(strokes)
    val room = free.takeIf { it.width > 0f && it.height > 0f } ?: DrawingBounds(right = width, bottom = height)
    return if (ink in room) blank else view.movedInto(room, ink)
}

private fun ViewportTransform.movedInto(room: DrawingBounds, ink: DrawingBounds): DrawingBounds {
    val shrink = minOf(a = 1f, b = room.width / ink.width, c = room.height / ink.height)
    val left = maxOf(a = room.left, b = minOf(a = ink.left, b = room.right - ink.width * shrink))
    val top = maxOf(a = room.top, b = minOf(a = ink.top, b = room.bottom - ink.height * shrink))
    val newScale = scale * shrink
    val newX = left - (ink.left - offsetX) * shrink
    val newY = top - (ink.top - offsetY) * shrink
    return DrawingBounds(
        left = -newX / newScale,
        top = -newY / newScale,
        right = (screenWidth - newX) / newScale,
        bottom = (screenHeight - newY) / newScale,
    )
}

private operator fun DrawingBounds.contains(ink: DrawingBounds) =
    ink.left >= left && ink.top >= top && ink.right <= right && ink.bottom <= bottom
