/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.game

/**
 * Why a local round clock may be stopped: the app is in the background or a game menu covers the canvas. A shared
 * nearby round keeps its common deadline, so only the network bridge pauses it.
 */
internal data class ClockHolds(val isActivityResumed: Boolean = false, val isMenuOpen: Boolean = false)

internal fun isClockAllowed(state: GameState, holds: ClockHolds): Boolean {
    // Lifecycle callbacks must not restart the clock while a retry is still loading.
    val isKeepNetworkDeadline = state.isNetworkGame && state.phase == GamePhase.Drawing && state.startedAtMillis != null
    val isLocalAllowed = holds.isActivityResumed && !holds.isMenuOpen && !state.isResumeHeld
    return isKeepNetworkDeadline || (state.isNetworkGame || isLocalAllowed) && !state.isLoading && state.error == null
}

internal fun GameReducer.setClockRunning(state: GameState, isRunning: Boolean, now: Long): GameState =
    if (isRunning) resume(state, now) else pause(state, now)

/** Leaving the app while a local clock runs keeps it stopped after returning, until the player chooses Resume. */
internal fun holdOnLeave(state: GameState): GameState {
    val isLocalClockRunning =
        !state.isNetworkGame && state.route == AppRoute.Game && state.phase == GamePhase.Drawing && !state.isPaused
    return if (isLocalClockRunning) state.copy(isResumeHeld = true) else state
}
