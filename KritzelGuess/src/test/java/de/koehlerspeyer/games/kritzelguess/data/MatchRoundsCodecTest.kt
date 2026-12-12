/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.data

import de.koehlerspeyer.games.kritzelguess.game.StatsOutcome
import de.koehlerspeyer.games.kritzelguess.game.multiplayer.MatchRounds
import de.koehlerspeyer.games.kritzelguess.game.playedRound
import de.koehlerspeyer.games.kritzelguess.ml.DrawingDifficulty
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MatchRoundsCodecTest {
    private val rounds =
        MatchRounds(
            matchId = "match one",
            played =
                mapOf(
                    1 to playedRound(target = "3d_printer", difficulty = DrawingDifficulty.HARD, elapsedMs = 6_500),
                    4 to playedRound(target = "owl", outcome = StatsOutcome.LEFT_EARLY),
                ),
            finishedRounds = 5,
            isLastAfterFirstRound = true,
        )

    @Test
    fun roundTripKeepsEverything() {
        assertEquals(rounds, MatchRoundsCodec.decode(MatchRoundsCodec.encode(rounds)))
    }

    @Test
    fun damagedRoundIsSkipped() {
        val text = MatchRoundsCodec.encode(rounds) + "\np 2 EASY RECOGNIZED soon 60000 kite\np 3 EASY"

        assertEquals(rounds, MatchRoundsCodec.decode(text))
    }

    @Test
    fun foreignTextGivesNothing() {
        assertNull(MatchRoundsCodec.decode(""))
        assertNull(MatchRoundsCodec.decode("kritzelguess-nearby-rounds 1\nm five 0 match"))
        assertNull(MatchRoundsCodec.decode("kritzelguess-player-stats 1\nm 5 0 match"))
    }
}
