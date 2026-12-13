/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui

import de.koehlerspeyer.games.kritzelguess.game.GameState
import de.koehlerspeyer.games.kritzelguess.game.multiplayer.MultiplayerMatchPhase
import de.koehlerspeyer.games.kritzelguess.game.multiplayer.MultiplayerMatchState

// A finished match holds the local clock, but that is no interruption: the last result's cue plays out.
internal fun MusicRequest.isHeldBack(): Boolean {
    val isMatchOver = sharedRound?.phase == MultiplayerMatchPhase.COMPLETE
    return state.isPaused && !isMatchOver || sharedRound?.isPaused == true
}

/** What the game shows, as the music controller hears it. */
internal data class MusicRequest(
    val state: GameState,
    val isEnabled: Boolean,
    val isLoopAllowed: Boolean,
    val sharedRound: MultiplayerMatchState?,
    val isDefeated: Boolean,
)

/** The shared round a result belongs to. */
internal val MultiplayerMatchState.roundKey: Pair<String, Int>?
    get() = round?.let { matchId to it.number }

/** Whether this state's last result is the one of [sharedRound]. */
internal fun GameState.isResultOfRound(sharedRound: MultiplayerMatchState?): Boolean {
    // A local game and an unknown shared round always match.
    val number = sharedRound?.round?.number ?: return true
    return number == currentRound
}

/** Tells this state's results apart from an earlier game's. */
internal val GameState.resultMarker: String
    get() = "$sessionId:${roundResults.size}"
