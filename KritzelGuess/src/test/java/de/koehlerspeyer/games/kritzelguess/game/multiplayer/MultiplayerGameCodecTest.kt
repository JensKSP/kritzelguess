/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.game.multiplayer

import de.koehlerspeyer.games.kritzelguess.ml.DrawingDifficulty
import de.koehlerspeyer.games.kritzelguess.multiplayer.PlayerSymbol
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MultiplayerGameCodecTest {
    @Test
    fun stateRoundTrip() {
        val engine =
            MultiplayerMatchEngine(
                matchId = "match",
                settings = MultiplayerSettings(),
                players =
                    listOf(
                        MultiplayerMatchPlayer(id = "a", name = "Anna"),
                        MultiplayerMatchPlayer(id = "b", name = "Ben", symbol = PlayerSymbol.STAG),
                    ),
            )
        engine.prepareRound("cat", DrawingDifficulty.HARD)
        engine.scheduleRound(1_000)
        engine.recordResult(
            playerId = "a",
            outcome = MultiplayerOutcome.RECOGNIZED,
            elapsedMs = 5_000,
            receivedAtMs = 6_000,
        )
        engine.tick(33_250)
        assertEquals(engine.state, MultiplayerGameCodec.decodeState(MultiplayerGameCodec.encodeState(engine.state)))
    }

    @Test
    fun rejectMalformedFrames() {
        val valid = MultiplayerGameCodec.encodeSettings(MultiplayerSettings())
        assertNull(MultiplayerGameCodec.decodeSettings(valid.copyOf(valid.size - 1)))
        assertNull(MultiplayerGameCodec.decodeSettings(valid + byteArrayOf(0)))
        assertNull(MultiplayerGameCodec.decodeSettings(valid.copyOf().also { it[0] = 100 }))
        assertNull(MultiplayerGameCodec.decodeState(valid))
        assertNull(MultiplayerGameCodec.decodeState(ByteArray(32 * 1024)))
    }

    @Test
    fun rejectInvalidResults() {
        val valid =
            MultiplayerGameCodec.encodeResult(
                MultiplayerRoundResult(playerId = "a", outcome = MultiplayerOutcome.TIMED_OUT, elapsedMs = 30_000),
            )
        assertNull(MultiplayerGameCodec.decodeResult(valid.copyOf().also { it[5] = 127 }))
        val invalid =
            MultiplayerGameCodec.encodeResult(
                MultiplayerRoundResult(
                    playerId = "a",
                    outcome = MultiplayerOutcome.TIMED_OUT,
                    elapsedMs = 30_000,
                    points = 100,
                ),
            )
        assertNull(MultiplayerGameCodec.decodeResult(invalid))
    }
}
