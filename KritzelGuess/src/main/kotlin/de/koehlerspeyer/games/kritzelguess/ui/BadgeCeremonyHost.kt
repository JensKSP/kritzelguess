/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.compose.currentStateAsState
import de.koehlerspeyer.games.kritzelguess.data.PlayerStatsRepository
import de.koehlerspeyer.games.kritzelguess.game.BadgeCeremony
import de.koehlerspeyer.games.kritzelguess.game.CeremonyStage
import de.koehlerspeyer.games.kritzelguess.game.GameState
import de.koehlerspeyer.games.kritzelguess.game.GameViewModel
import de.koehlerspeyer.games.kritzelguess.game.PlayerStats
import de.koehlerspeyer.games.kritzelguess.game.PlayerStatsRecorder
import de.koehlerspeyer.games.kritzelguess.game.badgeCeremony
import de.koehlerspeyer.games.kritzelguess.game.badgeStandings
import de.koehlerspeyer.games.kritzelguess.game.ceremonyStage
import de.koehlerspeyer.games.kritzelguess.game.mayStartCeremony
import de.koehlerspeyer.games.kritzelguess.game.multiplayer.ceremonyStage
import de.koehlerspeyer.games.kritzelguess.game.mustEndCeremony

/**
 * Instrumentation tests that are not about the ceremony turn it off, so a badge from an earlier test covers nothing.
 */
internal object BadgeCeremonies {
    var isEnabled by mutableStateOf(true)
}

/** The ceremony on screen, if any. */
@Stable
internal class BadgeCeremonyState {
    var current by mutableStateOf<BadgeCeremony?>(null)
        internal set
}

@Composable internal fun rememberBadgeCeremonyState(): BadgeCeremonyState = remember { BadgeCeremonyState() }

/**
 * Where a ceremony may run now: the nearby screens follow their match, the local ones the game. The first-start profile
 * page shows none.
 */
@Composable
internal fun ceremonyStage(
    gameViewModel: GameViewModel,
    state: GameState,
    isNearby: Boolean,
    isProfileSetup: Boolean,
): CeremonyStage {
    if (!isNearby) return if (isProfileSetup) CeremonyStage.NONE else state.ceremonyStage
    val shared by rememberMultiplayerController(gameViewModel).state.collectAsStateWithLifecycle()
    return shared.match.ceremonyStage
}

/**
 * Shows Player 1's unseen badge levels in one ceremony where [stage] allows it, once the game's sounds are free and
 * nothing covers the screen: neither what [isCovered] reports nor another dialog. Leaving the stage or the foreground,
 * a call or another dialog ends it unseen, so it plays again later.
 */
@Composable
internal fun BadgeCeremonyHost(
    state: BadgeCeremonyState,
    stage: CeremonyStage,
    audio: GameAudioActions,
    isCovered: Boolean,
    stats: PlayerStats,
) {
    val isAudioBusy = audio.isAudioBusy()
    val context = LocalContext.current
    val recorder = remember(context) { PlayerStatsRecorder(PlayerStatsRepository(context)) }
    val lifecycleOwner = LocalLifecycleOwner.current
    val lifecycle by lifecycleOwner.lifecycle.currentStateAsState()
    val isResumed = lifecycle.isAtLeast(Lifecycle.State.RESUMED)
    // Every dialog has a window of its own and takes the focus from the game's, so this also waits for them.
    val isWindowFocused = LocalWindowInfo.current.isWindowFocused
    val isStartAllowed =
        BadgeCeremonies.isEnabled &&
            mayStartCeremony(
                stage = stage,
                isResumed = isResumed,
                isAudioBusy = isAudioBusy,
                isCovered = isCovered || !isWindowFocused,
            )
    val isEndDue =
        !BadgeCeremonies.isEnabled ||
            mustEndCeremony(stage = stage, isResumed = isResumed, isAudioBusy = isAudioBusy, isCovered = isCovered)
    val isEndDueNow by rememberUpdatedState(isEndDue)
    val isIdle = state.current == null
    LaunchedEffect(key1 = isIdle && isStartAllowed, key2 = !isIdle && isEndDue, key3 = stats.unseen) {
        when {
            isIdle && isStartAllowed -> state.current = badgeCeremony(stats.unseen)
            !isIdle && isEndDue -> state.current = null
        }
    }
    // An interrupted ceremony leaves at once, before its last frame can mark its levels as seen.
    val current = state.current?.takeUnless { isEndDue } ?: return
    // While it runs the loop is silent, so its cue plays alone; the loop then continues where it stopped.
    val currentAudio by rememberUpdatedState(audio)
    DisposableEffect(Unit) {
        currentAudio.holdLoop(true)
        onDispose { currentAudio.holdLoop(false) }
    }
    // rememberCeremonySound closes the players when the ceremony leaves.
    @Suppress("MissingUseCall") val sound = rememberCeremonySound(state, current)
    BadgeCeremonyDialog(
        ceremony = current,
        standings = remember(stats) { stats.badgeStandings() },
        sound = sound,
        onFinished = {
            // An interruption that has not reached the composition yet keeps the levels unseen as well.
            val isResumedNow = lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)
            if (state.current === current && !isEndDueNow && isResumedNow) recorder.markSeen(current.levels)
        },
        onClose = { state.current = null },
    )
}

// The ceremony's players. A pause stops them at once and ends the ceremony unseen, rather than with the next frame,
// which could let them play on in the background.
@Composable
private fun rememberCeremonySound(state: BadgeCeremonyState, ceremony: BadgeCeremony): BadgeCeremonySound {
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    // The DisposableEffect below closes them.
    @Suppress("MissingUseCall") val sound = remember(ceremony) { BadgeCeremonySound(context) }
    DisposableEffect(sound, lifecycle) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_PAUSE) {
                sound.stop()
                if (state.current === ceremony) state.current = null
            }
        }
        lifecycle.addObserver(observer)
        onDispose {
            lifecycle.removeObserver(observer)
            sound.close()
        }
    }
    return sound
}
