/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.data

import de.koehlerspeyer.games.kritzelguess.game.Badge
import de.koehlerspeyer.games.kritzelguess.game.BadgeLevel
import de.koehlerspeyer.games.kritzelguess.game.GameFormat
import de.koehlerspeyer.games.kritzelguess.game.JourneyPicture
import de.koehlerspeyer.games.kritzelguess.game.JourneyTally
import de.koehlerspeyer.games.kritzelguess.game.PlayerStats
import de.koehlerspeyer.games.kritzelguess.game.StatsOutcome
import de.koehlerspeyer.games.kritzelguess.game.playedGame
import de.koehlerspeyer.games.kritzelguess.game.playedRound
import de.koehlerspeyer.games.kritzelguess.game.ranked
import de.koehlerspeyer.games.kritzelguess.game.record
import de.koehlerspeyer.games.kritzelguess.game.recordAll
import de.koehlerspeyer.games.kritzelguess.ml.DrawingDifficulty
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PlayerStatsCodecTest {
    private val stats =
        PlayerStats()
            .recordAll(
                listOf(
                    playedGame(),
                    playedGame(
                            listOf(
                                playedRound(
                                    target = "3d_printer",
                                    difficulty = DrawingDifficulty.HARD,
                                    elapsedMs = 6_500,
                                ),
                                playedRound(target = "owl", outcome = StatsOutcome.LEFT_EARLY),
                            ),
                        )
                        .ranked(playerCount = 4)
                        .copy(format = GameFormat.ALL_YOU_CAN_DRAW, matchRounds = 5),
                    playedGame(listOf(playedRound(outcome = StatsOutcome.WRITING_DETECTED)), isFinished = false),
                ),
            )
            .let { it.copy(recordedKeys = it.recordedKeys + "match:with spaces") }
            .record(JourneyPicture(promptId = "rabbit", difficulty = DrawingDifficulty.EASY, drawnMs = 4_200))
            .record(JourneyTally(mostStars = 2, finishedStops = setOf("farm", "lake"), goldenStops = setOf("farm")))

    @Test
    fun roundTripKeepsEverything() {
        val decoded = PlayerStatsCodec.decode(PlayerStatsCodec.encode(stats))

        assertEquals(stats, decoded)
        assertTrue(decoded.unseen.isNotEmpty())
        assertTrue(decoded.drawings.containsKey("3d_printer"))
    }

    @Test
    fun foreignTextGivesEmpty() {
        assertEquals(PlayerStats(), PlayerStatsCodec.decode(""))
        assertEquals(PlayerStats(), PlayerStatsCodec.decode("kritzelguess-player-stats 99\nb REGULAR 3"))
    }

    @Test
    fun damagedLinesAreSkipped() {
        val damaged =
            listOf(
                "b NO_SUCH_BADGE 1",
                "b REGULAR",
                "e LIGHTNING many",
                "r SOLO POINTS_CHALLENGE EASY 1 1",
                "d EASY 1 1 -",
                "s many",
                "f",
                "u LIGHTNING 0",
                "u LIGHTNING 4",
                "u FIRST_DOODLE 2",
                "u ON_A_ROLL 2 2",
                "u ON_A_ROLL 2 x",
                "z future line",
                "",
            )
        val text = (listOf(PlayerStatsCodec.encode(stats)) + damaged).joinToString(separator = "\n")

        assertEquals(stats, PlayerStatsCodec.decode(text))
    }

    @Test
    fun unseenKeepsThePreviousLevel() {
        val skipped = PlayerStats(unseen = listOf(BadgeLevel(badge = Badge.ON_A_ROLL, level = 3, previous = 1)))

        assertEquals(skipped, PlayerStatsCodec.decode(PlayerStatsCodec.encode(skipped)))
        // Versions without a ceremony stored no previous level and never showed a pin, so each one is new.
        val older = PlayerStatsCodec.decode("kritzelguess-player-stats 1\nu ON_A_ROLL 2")
        assertEquals(listOf(BadgeLevel(badge = Badge.ON_A_ROLL, level = 2, previous = 0)), older.unseen)
    }

    @Test
    fun multiLineTextIsDropped() {
        val broken = PlayerStats(recordedKeys = listOf("ok", "bad\nkey"), badges = mapOf(Badge.LIGHTNING to 1))

        val decoded = PlayerStatsCodec.decode(PlayerStatsCodec.encode(broken))

        assertEquals(listOf("ok"), decoded.recordedKeys)
        assertEquals(broken.badges, decoded.badges)
    }
}
