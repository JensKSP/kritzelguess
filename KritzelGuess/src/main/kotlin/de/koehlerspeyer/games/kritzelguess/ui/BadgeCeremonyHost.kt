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
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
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

/**
 * Instrumentation tests that are not about the ceremony turn it off, so a badge from an earlier test covers nothing.
 */
internal object BadgeCeremonies {
    var isEnabled by mutableStateOf(true)
}

/** The ceremony on screen, if any. While one runs the loops are silent, so its cue plays alone. */
@Stable
internal class BadgeCeremonyState {
    var current by mutableStateOf<BadgeCeremony?>(null)
        internal set

    val isRunning: Boolean
        get() = current != null

    /** The Music switch as the loops hear it: a ceremony pauses them, and they continue where they stopped. */
    fun allowsLoops(isMusicEnabled: Boolean): Boolean = isMusicEnabled && !isRunning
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
 * Shows Player 1's unseen badge levels in one ceremony where [stage] allows it, once the result cue has ended and
 * nothing [isCovered] the screen. Leaving the stage or the foreground ends it unseen, so Home replays it later.
 */
@Composable
internal fun BadgeCeremonyHost(
    state: BadgeCeremonyState,
    stage: CeremonyStage,
    isCuePlaying: Boolean,
    isCovered: Boolean,
    stats: PlayerStats,
) {
    val context = LocalContext.current
    val recorder = remember(context) { PlayerStatsRecorder(PlayerStatsRepository(context)) }
    val lifecycle by LocalLifecycleOwner.current.lifecycle.currentStateAsState()
    val isResumed = lifecycle.isAtLeast(Lifecycle.State.RESUMED)
    val isStartAllowed =
        BadgeCeremonies.isEnabled &&
            mayStartCeremony(stage = stage, isResumed = isResumed, isCuePlaying = isCuePlaying, isCovered = isCovered)
    val isEndDue = stage == CeremonyStage.NONE || !isResumed || !BadgeCeremonies.isEnabled
    val isIdle = state.current == null
    LaunchedEffect(key1 = isIdle && isStartAllowed, key2 = !isIdle && isEndDue, key3 = stats.unseen) {
        when {
            isIdle && isStartAllowed -> state.current = badgeCeremony(stats.unseen)
            !isIdle && isEndDue -> state.current = null
        }
    }
    val current = state.current ?: return
    // The DisposableEffect below closes each ceremony's players.
    @Suppress("MissingUseCall") val sound = remember(current) { BadgeCeremonySound(context) }
    DisposableEffect(sound) { onDispose { sound.close() } }
    BadgeCeremonyDialog(
        ceremony = current,
        standings = remember(stats) { stats.badgeStandings() },
        sound = sound,
        onFinished = { recorder.markSeen(current.levels) },
        onClose = { state.current = null },
    )
}
