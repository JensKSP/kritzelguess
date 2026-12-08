/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.multiplayer

import android.util.Log
import com.google.android.gms.common.api.ApiException
import de.koehlerspeyer.games.kritzelguess.BuildConfig
import java.util.Collections

internal enum class NearbyDropCause {
    IDLE,
    QUEUE_FULL,
    SEND_TASK,
    TRANSFER_FAILURE,
    REQUESTED,
}

/** Debug events contain only ephemeral peer ordinals, timing and bounded queue metadata. */
internal class NearbyDiagnostics(private val owner: NearbyMultiplayerSession) {
    private val peers = mutableMapOf<String, Int>()
    private val aliases = linkedMapOf<String, String>()
    private val lastStall = mutableMapOf<Int, Long>()
    private var lines = 0
    private val history = mutableListOf<String>()
    val historySnapshot: List<String>
        get() = synchronized(history) { Collections.unmodifiableList(history.toList()) }

    fun reset() {
        peers.clear()
        aliases.clear()
        lastStall.clear()
        lines = 0
        synchronized(history) { history.clear() }
    }

    fun localDrop(endpoint: String, cause: NearbyDropCause) =
        event(endpoint = endpoint, kind = "local_drop", details = "cause=$cause")

    fun sdkDisconnected(endpoint: String, isLocallyRequested: Boolean) =
        event(endpoint = endpoint, kind = "sdk_disconnected", details = "localRequested=$isLocallyRequested")

    fun roster(endpoint: String, isIncoming: Boolean, members: Int, missing: Int) =
        event(
            endpoint = endpoint,
            kind = if (isIncoming) "roster_received" else "roster_offer",
            details = "members=$members missing=$missing",
        )

    fun taskFailure(endpoint: String, failure: Exception) {
        val status = (failure as? ApiException)?.statusCode ?: -1
        event(endpoint = endpoint, kind = "send_task_failure", details = "status=$status")
    }

    fun terminal(transfer: NearbySendQueue.Transfer, status: Int, isSuccess: Boolean) {
        if (!BuildConfig.DEBUG) return
        val age = owner.now() - transfer.startedAtMs
        if (!isSuccess || age >= STALL_MS) {
            event(
                endpoint = transfer.endpoint,
                kind = "payload_terminal",
                details = "lane=${if (transfer.isReplay) "replay" else "control"} ageMs=$age status=$status",
            )
        }
    }

    fun replayExpired(transfer: NearbySendQueue.Transfer) =
        event(
            endpoint = transfer.endpoint,
            kind = "replay_expired",
            details = "ageMs=${owner.now() - transfer.startedAtMs}",
        )

    fun stalls(nowMs: Long) {
        if (!BuildConfig.DEBUG) return
        owner.peerEndpoints.values.toList().forEach { endpoint ->
            val snapshot = owner.outbox.snapshot(endpoint = endpoint, nowMs = nowMs)
            val peer = ordinal(endpoint)
            val hasStall = snapshot.controlAgeMs >= STALL_MS || snapshot.replayAgeMs >= STALL_MS
            if (hasStall && nowMs - (lastStall[peer] ?: 0) >= STALL_LOG_INTERVAL_MS) {
                lastStall[peer] = nowMs
                event(endpoint = endpoint, kind = "payload_stalled")
            }
        }
    }

    private fun event(endpoint: String, kind: String, details: String = "") {
        if (!BuildConfig.DEBUG || lines >= MAX_LINES) return
        val nowMs = owner.now()
        val peer = ordinal(endpoint)
        val player = aliases[endpoint]
        val lastInbound = player?.let { owner.lastSeen[it] }
        val inboundAge = lastInbound?.let { nowMs - it } ?: -1
        val snapshot = owner.outbox.snapshot(endpoint = endpoint, nowMs = nowMs)
        lines++
        val message =
            "t=$nowMs peer=$peer role=${owner.state.value.role} event=$kind $details " +
                "inboundAgeMs=$inboundAge controlAgeMs=${snapshot.controlAgeMs} " +
                "controlApiAgeMs=${snapshot.controlApiAgeMs} controlAccepted=${snapshot.controlAccepted} " +
                "replayAgeMs=${snapshot.replayAgeMs} controlQueued=${snapshot.controlQueued} " +
                "replayQueued=${snapshot.replayQueued} radioGeneration=${owner.radio.generation}"
        synchronized(history) { history.add(message) }
        Log.d(TAG, message)
    }

    private fun ordinal(endpoint: String): Int {
        val player = owner.endpointPlayers[endpoint] ?: aliases[endpoint] ?: return -1
        if (endpoint !in aliases && aliases.size >= MAX_ALIASES) aliases.remove(aliases.keys.first())
        aliases[endpoint] = player
        return peers[player]
            ?: if (peers.size < NearbyLimits.MAX_PLAYERS) {
                val ordinal = peers.size
                peers[player] = ordinal
                ordinal
            } else {
                -1
            }
    }

    private companion object {
        const val TAG = "NearbyTransport"
        const val STALL_MS = 1_000L
        const val STALL_LOG_INTERVAL_MS = 2_000L
        const val MAX_LINES = 400
        const val MAX_ALIASES = 16
    }
}
