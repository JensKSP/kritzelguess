/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.snapshotFlow
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/**
 * A scroll that keeps Player 1's place. A new window or text size lays a page or dialog out anew, and a layout in which
 * it fits resets its scroll position to the top. So whenever the room to scroll changes, the scroll returns to the
 * position Player 1 last scrolled to, as far as the new layout allows, also after a layout in which everything fit.
 * Positions that only a layout forced are not kept. Player 1 scrolling at the same time wins: that cancels only the
 * return, and the new position is kept instead. [above] gives the pixels a layout scrolls above the content the place
 * belongs to, such as an icon one of a dialog's layouts shows above its title and another leaves out, so the place does
 * not shift as the icon comes and goes. Until Player 1 scrolls, and whenever they scroll back to it, the place is the
 * very top.
 */
@Composable
internal fun rememberKeptScroll(above: () -> Int = { 0 }): ScrollState {
    val scroll = rememberScrollState()
    val kept = rememberSaveable { mutableIntStateOf(TOP) }
    val top by rememberUpdatedState(above)
    LaunchedEffect(scroll, kept) {
        var room = -1
        var shift = 0
        var restore: Job? = null
        snapshotFlow { Triple(first = scroll.value, second = scroll.maxValue, third = top()) }
            .collect { (offset, max, start) ->
                val target = (kept.intValue.toLong() + start).coerceIn(minimumValue = 0L, maximumValue = max.toLong())
                if (max != room || start != shift) {
                    room = max
                    shift = start
                    restore?.cancel()
                    if (offset.toLong() != target) restore = launch { scroll.scrollTo(target.toInt()) }
                } else if (offset.toLong() != target) {
                    kept.intValue = if (offset == 0) TOP else offset - start
                }
            }
    }
    return scroll
}

// A place above everything, so the scroll returns to the very top.
private const val TOP = Int.MIN_VALUE
