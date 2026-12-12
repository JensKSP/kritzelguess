/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.game.multiplayer

import android.content.Context
import android.util.Base64
import androidx.core.content.edit

/** Durable interruption marker is independent of the session credential, which dies with the process. */
internal class MultiplayerResultCache(context: Context) {
    private val preferences = context.getSharedPreferences("multiplayer_results", Context.MODE_PRIVATE)
    private var lastRevision = ""

    val hasAbandonedMatch: Boolean
        get() = preferences.getBoolean(ACTIVE_MATCH_KEY, false)

    /** This device's player ID in the cached match; a restored match keeps it while the new session has another. */
    val ownerId: String?
        get() = preferences.getString(OWNER_ID_KEY, null)

    fun store(match: MultiplayerMatchState, selfId: String) {
        val revision = "${match.matchId}:${match.hostEpoch}:${match.revision}"
        if (revision != lastRevision) {
            lastRevision = revision
            val encoded = Base64.encodeToString(MultiplayerGameCodec.encodeState(match), Base64.NO_WRAP)
            preferences.edit {
                putString("last_match", encoded)
                putString(OWNER_ID_KEY, selfId)
                putBoolean(ACTIVE_MATCH_KEY, !match.isFinalOutcomeCommitted)
            }
        }
    }

    @Suppress("SwallowedException") // A damaged cache cannot prevent returning to a new lobby.
    fun load(): MultiplayerMatchState? =
        try {
            preferences.getString("last_match", null)?.let {
                MultiplayerGameCodec.decodeState(Base64.decode(it, Base64.NO_WRAP))
            }
        } catch (_: IllegalArgumentException) {
            null
        }

    fun missingNames(match: MultiplayerMatchState?): List<String> {
        val owner = ownerId
        return match?.run { players.filter { it.id != owner }.map { it.name } }.orEmpty()
    }

    fun clearActiveMarker() = preferences.edit { putBoolean(ACTIVE_MATCH_KEY, false) }
}

internal val MultiplayerMatchState.isFinalOutcomeCommitted: Boolean
    get() =
        phase == MultiplayerMatchPhase.COMPLETE ||
            phase == MultiplayerMatchPhase.REVEAL && isMatchFinished && round?.isFinalized == true

private const val ACTIVE_MATCH_KEY = "active_match"
private const val OWNER_ID_KEY = "owner_id"
