/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.multiplayer

internal object NearbyLimits {
    const val MAX_PLAYERS = 4
    const val NAME_BYTES = 64
    const val LOBBY_CHARACTERS = 32
    const val NICKNAME_CHARACTERS = 16
    const val SECRET_BYTES = 32
    const val MAX_PAYLOAD_BYTES = 32_768
    const val FRAME_HEADER_BYTES = 5
    const val MIN_ENDPOINT_BYTES = 19
    const val MAX_ENDPOINT_BYTES = 128
    const val REPLAY_CHUNK_BYTES = 8_192
    const val REPLAY_QUEUE_LENGTH = 8
    const val REPLAY_TRANSFER_TIMEOUT_MS = 3_000L
    const val CONTROL_QUEUE_LENGTH = 64
    const val CONTROL_PENDING_LENGTH = 64
    const val HEARTBEAT_INTERVAL_MS = 1_000L
    const val DISCONNECT_DRAIN_MS = 1_000L
    // Four-device measurements showed about 10.3 seconds of SDK teardown blocking otherwise healthy peer traffic.
    const val SUSPECT_INTERVAL_MS = 12_000L
    const val RECONNECT_TIMEOUT_MS = 20_000L
    const val ADMISSION_TIMEOUT_MS = 30_000L
    const val PROOF_TIMEOUT_MS = 3_000L
    const val REOPEN_DELAY_MARGIN_MS = 10L
    const val LOCAL_NETWORK_API = 37
}
