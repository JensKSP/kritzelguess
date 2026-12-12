/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.data

import de.koehlerspeyer.games.kritzelguess.game.GameFormat
import de.koehlerspeyer.games.kritzelguess.game.GameMode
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
            format = GameFormat.ALL_YOU_CAN_DRAW,
            gameMode = GameMode.DIFFICULT,
            playerCount = 3,
            played =
                mapOf(
                    1 to playedRound(target = "3d_printer", difficulty = DrawingDifficulty.HARD, elapsedMs = 6_500),
                    4 to playedRound(target = "owl", outcome = StatsOutcome.LEFT_EARLY),
                ),
            finishedRounds = 5,
            isLastAfterFirstRound = true,
            isFinished = true,
            score = 2_400,
            rank = 2,
        )

    @Test
    fun roundTripKeepsEverything() {
        assertEquals(rounds, MatchRoundsCodec.decode(checkNotNull(MatchRoundsCodec.encode(rounds))))
    }

    @Test
    fun openMatchHasNoRank() {
        val open = rounds.copy(isFinished = false, score = 0, rank = null)

        assertEquals(open, MatchRoundsCodec.decode(checkNotNull(MatchRoundsCodec.encode(open))))
    }

    @Test
    fun damagedRoundIsSkipped() {
        val text = checkNotNull(MatchRoundsCodec.encode(rounds)) + "\np 2 EASY RECOGNIZED soon 60000 kite\np 3 EASY"

        assertEquals(rounds, MatchRoundsCodec.decode(text))
    }

    @Test
    fun multiLineIdsAreNotStored() {
        val broken = rounds.copy(played = rounds.played + (2 to playedRound(target = "kite\np 9 EASY")))

        assertEquals(rounds, MatchRoundsCodec.decode(checkNotNull(MatchRoundsCodec.encode(broken))))
        assertNull(MatchRoundsCodec.encode(rounds.copy(matchId = "match\r\nk 1")))
    }

    @Test
    fun foreignTextGivesNothing() {
        assertNull(MatchRoundsCodec.decode(""))
        assertNull(
            MatchRoundsCodec.decode("kritzelguess-nearby-rounds 1\nm five 0 0 0 - POINTS_CHALLENGE EASY 2 match"),
        )
        assertNull(MatchRoundsCodec.decode("kritzelguess-player-stats 1\nm 5 0 0 0 - POINTS_CHALLENGE EASY 2 match"))
    }
}
