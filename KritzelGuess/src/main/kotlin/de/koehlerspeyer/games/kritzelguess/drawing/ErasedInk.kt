/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.drawing

/** The ink from [before] a rub, and the [rest] that the eraser had left at a moment. */
internal data class ErasedInk(val before: List<Stroke>, val rest: List<Stroke>, val changedAtMs: Long)

private data class EraserMove(val from: PaperSpot, val to: PaperSpot, val atMs: Long)

// What was left after the first moves of a rub.
private data class InkMark(val moves: Int, val rest: List<Stroke>)

/**
 * The way of the eraser between putting it down and lifting it. A replay shows all of its work at the moment when it
 * last took ink away. If the drawing ends earlier, it shows what was left by then. That is worked out from the way, as
 * the ink after each move would fill the memory during a long rub. The last marks on the way keep that work short,
 * because a drawing ends only a moment before the eraser stops.
 */
internal class ErasedInkHistory(private val clock: () -> Long) {
    private var before = emptyList<Stroke>()
    private val moves = mutableListOf<EraserMove>()
    private var marks = emptyList<InkMark>()
    private var isLifted = true

    /** The eraser has turned the ink from [before] it came into [rest] with its way from one spot to the other. */
    fun changed(before: List<Stroke>, rest: List<Stroke>, from: PaperSpot, to: PaperSpot) {
        if (isLifted) {
            forget()
            this.before = before
        }
        isLifted = false
        moves += EraserMove(from = from, to = to, atMs = clock())
        if (moves.size % MOVES_PER_MARK == 0) marks = marks.takeLast(1) + InkMark(moves.size, rest)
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
        val mark = marks.lastOrNull { it.moves <= inTime.size } ?: InkMark(0, before)
        val rest = inTime.drop(mark.moves).fold(mark.rest) { ink, move -> ink.rubbed(from = move.from, to = move.to) }
        return ErasedInk(before = before, rest = rest, changedAtMs = inTime.last().atMs)
    }

    fun forget() {
        moves.clear()
        marks = emptyList()
        before = emptyList()
    }

    private companion object {
        const val MOVES_PER_MARK = 64
    }
}
