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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.snapshotFlow
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/**
 * A scroll that keeps Player 1's place. A new window or text size lays a page or dialog out anew, and a layout in which
 * it fits resets its scroll position to the top. So whenever the room to scroll changes, the scroll returns to the
 * position Player 1 last scrolled to, as far as the new layout allows, also after a layout in which everything fit.
 * Positions that only a layout forced are not kept. Player 1 scrolling at the same time wins: that cancels only the
 * return, and the new position is kept instead.
 */
@Composable
internal fun rememberKeptScroll(): ScrollState {
    val scroll = rememberScrollState()
    val kept = rememberSaveable { mutableIntStateOf(0) }
    LaunchedEffect(scroll, kept) {
        var room = -1
        var restore: Job? = null
        snapshotFlow { scroll.value to scroll.maxValue }
            .collect { (offset, max) ->
                val target = minOf(a = kept.intValue, b = max)
                if (max != room) {
                    room = max
                    restore?.cancel()
                    if (offset != target) restore = launch { scroll.scrollTo(target) }
                } else if (offset != target) {
                    kept.intValue = offset
                }
            }
    }
    return scroll
}
