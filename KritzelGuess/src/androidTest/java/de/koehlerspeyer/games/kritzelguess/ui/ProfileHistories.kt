/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui

import de.koehlerspeyer.games.kritzelguess.game.GameFormat
import de.koehlerspeyer.games.kritzelguess.game.GameKey
import de.koehlerspeyer.games.kritzelguess.game.GameMode
import de.koehlerspeyer.games.kritzelguess.game.GameTally
import de.koehlerspeyer.games.kritzelguess.game.PlayMode
import de.koehlerspeyer.games.kritzelguess.game.PlayerStats
import de.koehlerspeyer.games.kritzelguess.game.RoundKey
import de.koehlerspeyer.games.kritzelguess.game.RoundTally
import de.koehlerspeyer.games.kritzelguess.ml.DrawingDifficulty

// The longest history the statistics fit a Galaxy S25 with, without scrolling: every count of four digits, up to
// 9,999, many of them fours, the widest digits in the app's font. Five-digit counts may scroll there.
internal val FOUR_DIGIT_HISTORY =
    PlayerStats(
        rounds =
            DrawingDifficulty.entries.associate { difficulty ->
                RoundKey(mode = PlayMode.SOLO, format = GameFormat.POINTS_CHALLENGE, difficulty = difficulty) to
                    RoundTally(
                        rounds = 3_333,
                        recognized = 2_222,
                        timedOut = 555,
                        skipped = 333,
                        writingDetected = 222,
                        leftEarly = 111,
                        recognitionTotalMs = 2_222L * 9_000,
                        fastestMs = 1_200,
                        slowestMs = 59_000,
                    )
            },
        games =
            mapOf(
                GameKey(PlayMode.SOLO, GameFormat.POINTS_CHALLENGE, GameMode.INCREASING) to
                    GameTally(finished = 4_444, endedEarly = 999, perfect = 2_222, scoreTotal = 4_444L * 4_444),
                GameKey(PlayMode.PASS_AND_PLAY, GameFormat.POINTS_CHALLENGE, GameMode.INCREASING) to
                    GameTally(finished = 4_444, wins = 4_444, scoreTotal = 4_444L * 4_444, bestScore = 9_999),
                GameKey(PlayMode.SOLO, GameFormat.ALL_YOU_CAN_DRAW, GameMode.INCREASING) to
                    GameTally(finished = 1, recognized = 4_444, bestStreak = 4_444, streakTotal = 4_444),
            ),
    )

// The histories of years of play, which change only the statistics.
internal val PlayerStats.isLong: Boolean
    get() = this == FOUR_DIGIT_HISTORY || this == ProfileLayoutTest.LONG_HISTORY

// How a test case names its history.
internal val PlayerStats.label: String
    get() =
        when {
            games.isEmpty() -> " empty"
            this == FOUR_DIGIT_HISTORY -> " four digits"
            this == ProfileLayoutTest.LONG_HISTORY -> " five digits"
            else -> ""
        }
