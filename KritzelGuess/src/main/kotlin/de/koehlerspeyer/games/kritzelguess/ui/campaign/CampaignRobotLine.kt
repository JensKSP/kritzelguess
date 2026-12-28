/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui.campaign

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import de.koehlerspeyer.games.kritzelguess.R
import de.koehlerspeyer.games.kritzelguess.game.campaign.CampaignEngine
import de.koehlerspeyer.games.kritzelguess.ui.RobotBubble
import de.koehlerspeyer.games.kritzelguess.ui.RobotWords
import de.koehlerspeyer.games.kritzelguess.ui.doodleName

/** The robot's words, or why it is not there. */
@Composable
internal fun RobotOrNotice(model: PaperModel, isBlank: Boolean) {
    val engine = model.state.engine
    // A new drawing waits for the robot. One that it has guessed goes on meanwhile.
    val isWaiting = engine == CampaignEngine.Loading && !model.attempt.isGuessed
    if (isWaiting || engine == CampaignEngine.Unavailable) {
        EngineNotice(engine, model.actions::retryEngine)
    } else {
        RobotBubble(
            words = robotWords(model, isBlank),
            round = model.attempt.round,
            isBlank = isBlank,
            onHistory = model.onHistory,
        )
    }
}

// The bubble shows only what a child understands at a glance: a question mark, a guess or the word itself.
@Composable
private fun robotWords(model: PaperModel, isBlank: Boolean): RobotWords {
    val attempt = model.attempt
    val guess = attempt.round.guessHistory.lastOrNull()
    val checking = stringResource(R.string.campaign_checking)
    return when {
        attempt.isGuessed -> {
            val known = stringResource(R.string.campaign_known, doodleName(attempt.place.promptId))
            RobotWords(
                known,
                spoken = stringResource(R.string.campaign_guessed, doodleName(attempt.place.promptId)),
            )
        }
        isBlank -> {
            RobotWords(QUESTION, spoken = stringResource(R.string.campaign_draw_hint))
        }
        guess == null -> {
            RobotWords(
                QUESTION,
                spoken = if (attempt.isChecking) checking else stringResource(R.string.campaign_watching),
            )
        }
        else -> {
            val question = stringResource(R.string.campaign_guess_question, doodleName(guess.label))
            val advice = if (attempt.isChecking) checking else stringResource(R.string.campaign_guess_wrong)
            RobotWords(question, spoken = "$question $advice")
        }
    }
}

private const val QUESTION = "?"
