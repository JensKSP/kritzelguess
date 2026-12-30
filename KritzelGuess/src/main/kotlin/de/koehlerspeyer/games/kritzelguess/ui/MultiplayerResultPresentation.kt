/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui

import de.koehlerspeyer.games.kritzelguess.game.GameFormat
import de.koehlerspeyer.games.kritzelguess.game.multiplayer.MultiplayerMatchPlayer
import de.koehlerspeyer.games.kritzelguess.game.multiplayer.MultiplayerMatchState
import de.koehlerspeyer.games.kritzelguess.game.multiplayer.MultiplayerUiState
import de.koehlerspeyer.games.kritzelguess.game.multiplayer.isFinalOutcomeCommitted
import de.koehlerspeyer.games.kritzelguess.multiplayer.LobbyConnectivity
import de.koehlerspeyer.games.kritzelguess.multiplayer.MultiplayerLobbyState

internal fun needsMultiplayerLeaveConfirm(
    lobby: MultiplayerLobbyState,
    match: MultiplayerMatchState?,
): Boolean {
    val isHostingGroup = lobby.isHost && lobby.players.size > 1
    val isUnfinishedMatch = match != null && !match.isMatchFinished && !lobby.isDefeated
    return isHostingGroup || isUnfinishedMatch
}

/** A lost connection ends the match on this screen, unless its final result was already certain. */
internal fun isMultiplayerDefeated(lobby: MultiplayerLobbyState, state: MultiplayerUiState): Boolean =
    state.match?.isFinalOutcomeCommitted != true && (lobby.isDefeated || state.isConnectionDefeat)

/** The connection news to show in a dialog. The defeat screen already says that nobody came back. */
internal fun visibleMultiplayerNotice(lobby: MultiplayerLobbyState, state: MultiplayerUiState): Int? =
    lobby.notice.takeUnless {
        isMultiplayerDefeated(lobby, state) && it == LobbyConnectivity.lossNotice(lobby.isHost)
    }

/** Use the committed result roster, never mutable transport status after the match. */
internal fun multiplayerWinners(match: MultiplayerMatchState): List<MultiplayerMatchPlayer> {
    val eligible = match.players.filter { !it.isForfeited }
    val score: (MultiplayerMatchPlayer) -> Int = {
        if (match.settings.format == GameFormat.POINTS_CHALLENGE) it.totalPoints else it.completedRounds
    }
    val highest = eligible.maxOfOrNull(score) ?: return emptyList()
    return eligible.filter { score(it) == highest }
}
