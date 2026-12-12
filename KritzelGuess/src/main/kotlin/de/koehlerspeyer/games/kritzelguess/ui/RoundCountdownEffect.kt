/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui

import android.os.SystemClock
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.currentStateAsState
import de.koehlerspeyer.games.kritzelguess.game.GameState
import de.koehlerspeyer.games.kritzelguess.game.multiplayer.MultiplayerMatchState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

/**
 * Plays this device's countdown ticks with a short haptic each and hurries the gameplay loop near its round's end. The
 * haptics follow the system's touch feedback setting. Ticks and haptics belong to the visible game; the controller also
 * keeps the ticks out of the background. Composed before the music update, so a loop that starts plays at its tempo.
 */
@Composable
internal fun RoundCountdownEffect(
    state: GameState,
    sharedRound: MultiplayerMatchState?,
    clockOffsetMs: Long,
    isDefeated: Boolean,
    music: GameMusicController,
) {
    val deadlines =
        roundDeadlines(
            state = state,
            sharedRound = sharedRound,
            clockOffsetMs = clockOffsetMs,
            isDefeated = isDefeated,
        )
    val lifecycleState by LocalLifecycleOwner.current.lifecycle.currentStateAsState()
    val haptics = LocalHapticFeedback.current
    CountdownTicksEffect(
        deadlineMs = deadlines.drawing?.takeIf { lifecycleState.isAtLeast(Lifecycle.State.RESUMED) },
        roundKey = state.sessionId to state.roundId,
    ) { tick ->
        music.countdownTick(tick.isHigh)
        haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
    }
    val isRushed = rememberMusicRush(deadlines.loop)
    LaunchedEffect(music, isRushed) { music.setRushed(isRushed) }
}

// Deadlines are times on SystemClock.elapsedRealtime(), the clock of the game and the shared round. The waits use the
// main thread's real timers rather than Compose's frame clock, which tests control, so both always agree.
private suspend fun waitUntilElapsed(timeMs: Long) =
    withContext(Dispatchers.Main) { delay(timeMs - SystemClock.elapsedRealtime()) }

/** The last tick played in one round, so that a pause or a clock correction never repeats it. */
private class CountdownProgress {
    var lastSecondsLeft: Int? = null
}

/**
 * Calls [onTick] at each tick toward [deadlineMs]. A new deadline, as after a pause or a clock correction, continues
 * after the last tick of [roundKey]; no deadline stops the ticks still to come.
 */
@Composable
internal fun CountdownTicksEffect(deadlineMs: Long?, roundKey: Any, onTick: (CountdownTick) -> Unit) {
    val progress = remember(roundKey) { CountdownProgress() }
    val currentOnTick by rememberUpdatedState(onTick)
    LaunchedEffect(deadlineMs, progress) {
        if (deadlineMs != null) {
            var tick = nextTick(deadlineMs, SystemClock.elapsedRealtime(), progress.lastSecondsLeft)
            while (tick != null) {
                waitUntilElapsed(tick.atMs)
                progress.lastSecondsLeft = tick.secondsLeft
                currentOnTick(tick)
                tick = nextTick(deadlineMs, SystemClock.elapsedRealtime(), tick.secondsLeft)
            }
        }
    }
}

/**
 * Whether the gameplay loop should play faster for its round ending at [deadlineMs]. The answer comes from the clock
 * whenever the caller recomposes, and this wakes the caller once when the time comes, so the loop returns to its normal
 * tempo in the same frame that the deadline goes away.
 */
@Composable
internal fun rememberMusicRush(deadlineMs: Long?): Boolean {
    var wakeups by remember { mutableIntStateOf(0) }
    LaunchedEffect(deadlineMs) {
        if (deadlineMs != null && rushDelayMs(deadlineMs, SystemClock.elapsedRealtime()) > 0) {
            while (rushDelayMs(deadlineMs, SystemClock.elapsedRealtime()) > 0) {
                waitUntilElapsed(deadlineMs - MUSIC_RUSH_MS)
            }
            wakeups++
        }
    }
    // Reading the counter makes the wakeup recompose the caller.
    return wakeups >= 0 && deadlineMs != null && rushDelayMs(deadlineMs, SystemClock.elapsedRealtime()) == 0L
}
