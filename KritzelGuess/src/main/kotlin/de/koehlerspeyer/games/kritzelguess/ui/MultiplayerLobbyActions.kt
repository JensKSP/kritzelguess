/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui

import de.koehlerspeyer.games.kritzelguess.game.multiplayer.MultiplayerSettings
import de.koehlerspeyer.games.kritzelguess.multiplayer.PlayerSymbol

internal data class MultiplayerLobbyActions(
    val nickname: (String) -> Unit,
    val symbol: (PlayerSymbol) -> Unit,
    val join: (String) -> Unit,
    val cancelJoin: () -> Unit,
    val kick: (String) -> Unit,
    val ready: () -> Unit,
    val start: () -> Unit,
    val settings: (MultiplayerSettings) -> Unit,
    val leave: () -> Unit,
)

internal data class PreparationActions(val retry: () -> Unit, val remove: (String) -> Unit, val leave: () -> Unit)

internal data class RevealActions(val next: () -> Unit, val returnToLobby: () -> Unit, val leave: () -> Unit)
