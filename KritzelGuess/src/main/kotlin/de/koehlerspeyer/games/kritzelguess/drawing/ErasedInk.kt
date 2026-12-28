/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.drawing

/** The ink from [before] a rub, and the [rest] that the eraser had left at a moment. */
internal data class ErasedInk(val before: List<Stroke>, val rest: List<Stroke>, val changedAtMs: Long)

private data class EraserMove(val from: PaperSpot, val to: PaperSpot, val atMs: Long)

/**
 * The way of the eraser between putting it down and lifting it. A replay shows all of its work at the moment when it
 * last took ink away. If the drawing ends earlier, it shows what was left by then. That is worked out from the way, as
 * the ink after each move would fill the memory during a long rub.
 */
internal class ErasedInkHistory(private val clock: () -> Long) {
    private val moves = mutableListOf<EraserMove>()
    private var before = emptyList<Stroke>()
    private var isLifted = true

    /** The eraser has taken ink away between two spots. [before] is the ink from before it came. */
    fun changed(before: List<Stroke>, from: PaperSpot, to: PaperSpot) {
        if (isLifted) forget()
        isLifted = false
        this.before = before
        moves += EraserMove(from = from, to = to, atMs = clock())
    }

    /** The eraser has lifted. Returns when it last took ink away. */
    fun lifted(): Long {
        isLifted = true
        return moves.lastOrNull()?.atMs ?: clock()
    }

    /** What the last rub had left at [endedAtMs], or null unless it took ink away both by then and later. */
    fun cutAt(endedAtMs: Long): ErasedInk? {
        val inTime = moves.takeWhile { it.atMs <= endedAtMs }
        if (inTime.isEmpty() || inTime.size == moves.size) return null
        val rest = inTime.fold(before) { strokes, move -> strokes.rubbed(from = move.from, to = move.to) }
        return ErasedInk(before = before, rest = rest, changedAtMs = inTime.last().atMs)
    }

    fun forget() {
        moves.clear()
        before = emptyList()
    }
}
