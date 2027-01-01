/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.game.campaign

import de.koehlerspeyer.games.kritzelguess.game.GameState
import de.koehlerspeyer.games.kritzelguess.game.RoundTransitions

/** Once the player is done, the robot says whatever it still has to say at this pace. Each word can just be read. */
internal const val CHECK_INTERVAL_MS = 800L

/**
 * The player is done with an unguessed drawing. A robot that still has something to say or to look at does so in quick
 * steps. Otherwise its choices show at once.
 */
internal fun CampaignTurn.withCheck(now: Long): CampaignTurn =
    when {
        strokeCount == 0 || attempt.isGuessed || attempt.isPenDown -> this
        attempt.isLastLook -> this
        !isGuessing || attempt.isStuck -> withHelp(isShown = true)
        else -> withQuickGuesses(now)
    }

private fun CampaignTurn.withQuickGuesses(now: Long): CampaignTurn {
    val nextGuessAtMs = RoundTransitions.elapsed(attempt.round, now) + CHECK_INTERVAL_MS
    val round = attempt.round.copy(nextGuessAtMs = nextGuessAtMs)
    return copy(attempt = attempt.copy(round = round, isChecking = true), isHelpDeclined = false)
}

/** While the player waits for the robot, the next guess never takes longer than a quick step. */
internal fun CampaignTurn.paced(round: GameState, now: Long): GameState {
    if (!attempt.isChecking) return round
    val soon = RoundTransitions.elapsed(round, now) + CHECK_INTERVAL_MS
    return round.copy(nextGuessAtMs = round.nextGuessAtMs.coerceAtMost(soon))
}
