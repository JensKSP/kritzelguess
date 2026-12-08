/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.game.multiplayer

/** Spectators retain transport membership but never enter the drawing pause quorum. */
internal fun requiresMatchConnectionPause(
    match: MultiplayerMatchState,
    connectedIds: Set<String>,
    coordinatorId: String?,
    isRecovering: Boolean,
): Boolean {
    val isCoordinatorMissing = coordinatorId !in connectedIds
    val isPlayerMissing = match.activePlayers.any { it.id !in connectedIds }
    return isRecovering || isCoordinatorMissing || isPlayerMissing || !hasSessionCompanion(connectedIds)
}

/** A surviving drawing role still needs an actual linked member, including a spectator. */
internal fun hasSessionCompanion(connectedIds: Set<String>): Boolean = connectedIds.size >= MIN_SESSION_MEMBERS

private const val MIN_SESSION_MEMBERS = 2
