/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.drawing

/** What was left of the strokes at a moment. */
internal data class ErasedInk(val strokes: List<Stroke>, val changedAtMs: Long)

/**
 * The eraser's work between putting it down and lifting it. A replay shows all of it at the moment of the last change.
 * If the drawing ends earlier, it shows what the eraser had taken away by then.
 */
internal class ErasedInkHistory(private val clock: () -> Long) {
    private val changes = mutableListOf<ErasedInk>()
    private var before = emptyList<Stroke>()
    private var isLifted = true

    /** The eraser has left these [strokes]. */
    fun changed(strokes: List<Stroke>) {
        if (isLifted) changes.clear()
        isLifted = false
        changes += ErasedInk(strokes, clock())
    }

    /** The eraser has lifted after its work on the strokes from [before]. Returns what it has left. */
    fun lifted(before: List<Stroke>): ErasedInk {
        this.before = before
        isLifted = true
        return changes.last()
    }

    /** The strokes from before the last rub and what was left at [endedAtMs], or null if nothing came later. */
    fun cutAt(endedAtMs: Long): Pair<List<Stroke>, ErasedInk>? {
        val isLate = changes.isNotEmpty() && changes.last().changedAtMs > endedAtMs
        return changes.lastOrNull { it.changedAtMs <= endedAtMs }?.takeIf { isLate }?.let { before to it }
    }
}
