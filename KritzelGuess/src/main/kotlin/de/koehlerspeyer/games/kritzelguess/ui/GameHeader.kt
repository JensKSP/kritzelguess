/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.testTag
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import de.koehlerspeyer.games.kritzelguess.R
import de.koehlerspeyer.games.kritzelguess.game.GamePhase
import de.koehlerspeyer.games.kritzelguess.game.GameState
import de.koehlerspeyer.games.kritzelguess.ml.DrawingDifficulty

/**
 * The header of a game against the clock. Its first row is the same as on the journey. Below are the round, the points
 * at stake and the time. Everything else, such as the model name or banked totals, waits for the round result.
 */
@Composable
internal fun GameHeader(state: GameState, onExit: () -> Unit, promptMaxLines: Int) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        val word = doodleName(state.target).takeIf { state.phase != GamePhase.WaitingToDraw }
        SheetHeader(
            word = SheetWord(text = word, tag = "target", maxLines = promptMaxLines),
            back = {
                if (state.isPractice) {
                    SheetBackButton(stringResource(R.string.back), tag = "practice_back", onClick = onExit)
                } else {
                    SheetBackButton(stringResource(R.string.exit_game), tag = "game_exit", onClick = onExit)
                }
            },
        ) {
            if (state.isPractice) {
                Text(
                    text = stringResource(R.string.practice_title),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        }
        if (!state.isPractice) {
            Row(
                Modifier.padding(start = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                RoundName(state, Modifier.weight(1f))
                ScoreHeart(state)
                RoundClock(state)
            }
            if (state.roundDurationMs > 0) {
                MaypoleTimer(
                    fraction = state.roundTimeLeftMs / state.roundDurationMs.toFloat(),
                    modifier = Modifier.padding(top = 4.dp, start = 4.dp),
                )
            }
        }
    }
}

@Composable
private fun RoundName(state: GameState, modifier: Modifier) {
    Column(modifier) {
        if (state.isMultiplayer) {
            Text(
                text = stringResource(R.string.player_turn, state.players[state.currentPlayerIndex]),
                style = MaterialTheme.typography.titleSmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.testTag("current_player"),
            )
        }
        RoundLine(state)
    }
}

// The difficulty has a line of its own, because the points and the clock leave little room beside them.
@Composable
private fun RoundLine(state: GameState) {
    Text(
        text =
            if (state.isAllYouCanDraw) {
                stringResource(R.string.all_you_can_draw)
            } else {
                stringResource(R.string.round_label, state.currentRound, state.totalRounds)
            },
        style = MaterialTheme.typography.labelLarge,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
    Text(
        text = modelDifficultyName(state.selectedModel),
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.primary,
        maxLines = 1,
        modifier = Modifier.testTag("round_difficulty"),
    )
}

// Points at stake, or the streak in All you can draw, piped on a gingerbread heart; screen readers hear it in full.
@Composable
private fun ScoreHeart(state: GameState) {
    val label =
        if (state.isAllYouCanDraw) {
            stringResource(R.string.streak_score, state.totalScore)
        } else {
            stringResource(R.string.points_label, state.remainingScore)
        }
    GingerbreadHeart(
        text = (if (state.isAllYouCanDraw) state.totalScore else state.remainingScore).toString(),
        modifier =
            Modifier.clearAndSetSemantics {
                text = AnnotatedString(label)
                testTag = "fullscreen_points"
            },
        size = DpSize(width = 58.dp, height = 52.dp),
        style = MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = "tnum", fontWeight = FontWeight.Bold),
    )
}

@Composable
internal fun modelDifficultyName(model: DrawingDifficulty): String =
    stringResource(
        when (model) {
            DrawingDifficulty.EASY -> R.string.mode_easy
            DrawingDifficulty.MEDIUM -> R.string.mode_medium
            DrawingDifficulty.HARD -> R.string.mode_difficult
        },
    )
