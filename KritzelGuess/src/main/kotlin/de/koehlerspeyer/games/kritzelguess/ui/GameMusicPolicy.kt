/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui

import de.koehlerspeyer.games.kritzelguess.game.AppRoute
import de.koehlerspeyer.games.kritzelguess.game.GamePhase
import de.koehlerspeyer.games.kritzelguess.game.GameState
import de.koehlerspeyer.games.kritzelguess.game.multiplayer.MultiplayerMatchPhase
import de.koehlerspeyer.games.kritzelguess.game.multiplayer.MultiplayerMatchState
import de.koehlerspeyer.games.kritzelguess.game.multiplayer.isFinalOutcomeCommitted
import de.koehlerspeyer.games.kritzelguess.multiplayer.LobbyRole
import de.koehlerspeyer.games.kritzelguess.multiplayer.MultiplayerLobbyState

/** Shared sessions have one music source; this permission does not apply to result cues. */
internal fun isSessionMusicAllowed(lobby: MultiplayerLobbyState): Boolean =
    lobby.isHost || lobby.role in setOf(LobbyRole.ALONE, LobbyRole.CLOSED)

/** Only the game coordinator's explicit defeat can produce a loss cue, never idle transport loss. */
internal fun multiplayerDefeatCueKey(
    match: MultiplayerMatchState?,
    isConnectionDefeat: Boolean,
    sessionId: String,
): String? {
    if (!isConnectionDefeat || match?.isFinalOutcomeCommitted == true) return null
    return match?.matchId ?: "session:$sessionId"
}

/** The shared round owns network music even after this host's own drawing has finished. */
internal fun gameMusicTrack(
    state: GameState,
    isLoopAllowed: Boolean,
    sharedRound: MultiplayerMatchState?,
): GameMusicTrack? =
    when {
        !isLoopAllowed || state.isPaused || sharedRound?.isPaused == true -> null
        sharedRound != null ->
            when (sharedRound.phase) {
                MultiplayerMatchPhase.DRAWING -> GameMusicTrack.GAMEPLAY
                MultiplayerMatchPhase.PREPARING,
                MultiplayerMatchPhase.COUNTDOWN -> GameMusicTrack.MENU
                MultiplayerMatchPhase.COLLECTING,
                MultiplayerMatchPhase.REVEAL,
                MultiplayerMatchPhase.COMPLETE,
                MultiplayerMatchPhase.INTERRUPTED -> null
            }
        state.route != AppRoute.Game || state.phase == GamePhase.WaitingToDraw -> GameMusicTrack.MENU
        state.phase == GamePhase.Drawing -> GameMusicTrack.GAMEPLAY
        else -> null
    }
