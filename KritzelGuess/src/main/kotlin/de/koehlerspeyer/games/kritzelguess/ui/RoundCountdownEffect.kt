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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import de.koehlerspeyer.games.kritzelguess.game.GameState
import de.koehlerspeyer.games.kritzelguess.game.multiplayer.MultiplayerMatchState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

/**
 * Plays this device's countdown ticks with a short haptic each and hurries the gameplay loop near its round's end. The
 * haptics follow the system's touch feedback setting. Composed before the music update, so a loop that starts plays at
 * its tempo.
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
    val haptics = LocalHapticFeedback.current
    CountdownTicksEffect(deadlineMs = deadlines.drawing, roundKey = countdownRoundKey(state, sharedRound)) { tick ->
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

// The game state that changed while the app was away, such as a local round held on leaving, reaches the composition
// with the first frame back in front, and a changed deadline restarts the ticks there. Until the frame after it, this
// effect's deadline may be stale.
private suspend fun awaitFreshState() = repeat(times = 2) { withFrameNanos {} }

/**
 * Calls [onTick] at each tick toward [deadlineMs] while the app is in front. Compose stops recomposing in the
 * background, so the ticks follow the lifecycle directly rather than a recomposed deadline. A new deadline, as after a
 * pause or a clock correction, continues after the last tick of [roundKey]. That tick is saved with its round, so an
 * Activity recreation never repeats it either, nor carries it into a later round: a nearby match goes on while the app
 * is away. No deadline stops the ticks still to come.
 */
@Composable
internal fun CountdownTicksEffect(deadlineMs: Long?, roundKey: String, onTick: (CountdownTick) -> Unit) {
    var played by rememberSaveable { mutableStateOf<Pair<String, Int>?>(null) }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val currentOnTick by rememberUpdatedState(onTick)
    LaunchedEffect(key1 = deadlineMs, key2 = roundKey, key3 = lifecycle) {
        if (deadlineMs != null) {
            lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
                // Ticks still to come when the countdown starts count from here, not from after the wait for fresh
                // state, so a tick due during that wait still sounds, if not too late.
                val startedAt = SystemClock.elapsedRealtime()
                awaitFreshState()
                val last = played.secondsLeftIn(roundKey)
                val first = firstTick(deadlineMs, startedAt, last)
                // Seen before its first tick, the round keeps the tolerance for that tick if the countdown restarts.
                if (last == null && first != null) played = roundKey to first.secondsLeft + 1
                awaitTicks(first, deadlineMs) { tick ->
                    played = roundKey to tick.secondsLeft
                    // A tick that a stalled main thread delayed too long is skipped rather than played late.
                    if (tick.isDue(SystemClock.elapsedRealtime())) currentOnTick(tick)
                }
            }
        }
    }
}

// Passes each tick from [first] on to [consume] at its time. A tick waits for its frame: a pause, skip or recognition
// just before it is composed first and ends the countdown before the tick sounds or counts.
private suspend fun awaitTicks(first: CountdownTick?, deadlineMs: Long, consume: (CountdownTick) -> Unit) {
    var tick = first
    while (tick != null) {
        waitUntilElapsed(tick.atMs)
        withFrameNanos {}
        consume(tick)
        tick = nextTick(deadlineMs, SystemClock.elapsedRealtime(), tick.secondsLeft)
    }
}

// The last tick played in [roundKey], if the saved tick belongs to it.
private fun Pair<String, Int>?.secondsLeftIn(roundKey: String): Int? =
    if (this != null && first == roundKey) second else null

/**
 * Whether the gameplay loop should play faster for its round ending at [deadlineMs]. The answer comes from the clock
 * whenever the caller recomposes, and this wakes the caller once when the time comes, so the loop returns to its normal
 * tempo in the same frame that the deadline goes away. The wait starts again each time the app returns to the front:
 * its timer stands still while the device sleeps, but the deadline's clock does not.
 */
@Composable
internal fun rememberMusicRush(deadlineMs: Long?): Boolean {
    var wakeups by remember { mutableIntStateOf(0) }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(key1 = deadlineMs, key2 = lifecycle) {
        if (deadlineMs != null) {
            lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
                while (rushDelayMs(deadlineMs, SystemClock.elapsedRealtime()) > 0) {
                    waitUntilElapsed(deadlineMs - MUSIC_RUSH_MS)
                }
                // This also wakes the caller when the time came between its composition and this effect, or while the
                // app was away.
                wakeups++
            }
        }
    }
    // Reading the counter makes the wakeup recompose the caller.
    return wakeups >= 0 && deadlineMs != null && rushDelayMs(deadlineMs, SystemClock.elapsedRealtime()) == 0L
}
