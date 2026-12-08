/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.game

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

private const val STATE_TICK_INTERVAL_MS = 50L

internal fun CoroutineScope.gameTicker(onTick: () -> Unit): Job = launch {
    while (isActive) {
        delay(STATE_TICK_INTERVAL_MS)
        onTick()
    }
}
