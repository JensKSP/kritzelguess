/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import de.koehlerspeyer.games.kritzelguess.R
import de.koehlerspeyer.games.kritzelguess.game.GamePhase
import de.koehlerspeyer.games.kritzelguess.game.GameState
import de.koehlerspeyer.games.kritzelguess.game.RoundOutcome
import de.koehlerspeyer.games.kritzelguess.ml.DrawingDifficulty
import de.koehlerspeyer.games.kritzelguess.ui.theme.Himmelblau
import de.koehlerspeyer.games.kritzelguess.ui.theme.Ink
import de.koehlerspeyer.games.kritzelguess.ui.theme.Senf

private const val TIMER_TILT_DEGREES = 2f
private const val HIDDEN_PROMPT_WIDTH = .85f
private const val QUESTION_TILT_DEGREES = -6f
private const val SCRIBBLE_MARGIN = .06f
private const val SCRIBBLE_STEP = .45f

@Composable
internal fun GameHeader(state: GameState, onExit: () -> Unit, promptMaxLines: Int) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        if (state.isMultiplayer) {
            Text(
                stringResource(R.string.player_turn, state.players[state.currentPlayerIndex]),
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.testTag("current_player"),
            )
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onExit, modifier = Modifier.size(48.dp)) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, stringResource(R.string.exit_game))
            }
            Column(Modifier.weight(1f)) {
                Text(
                    if (state.isAllYouCanDraw) {
                        stringResource(R.string.all_you_can_draw)
                    } else {
                        stringResource(R.string.round_label, state.currentRound, state.totalRounds)
                    },
                    style = MaterialTheme.typography.labelLarge,
                )
                Text(
                    text = stringResource(R.string.round_difficulty, modelDifficultyName(state.selectedModel)),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.testTag("round_difficulty"),
                )
            }
            Text(
                if (state.isAllYouCanDraw) {
                    stringResource(R.string.streak_score, state.totalScore)
                } else {
                    stringResource(R.string.points_label, state.remainingScore)
                },
                modifier = Modifier.testTag("fullscreen_points"),
                style = MaterialTheme.typography.labelLarge,
            )
        }
        // A nearby match keeps the header to round, difficulty and points: its shared standings appear between
        // rounds and the participant strip shows everyone, so the model name and this device's totals stay out.
        if (!state.isNetworkGame) SoloRoundDetails(state)
        DrawingPrompt(state, promptMaxLines)
    }
}

@Composable
private fun SoloRoundDetails(state: GameState) {
    Text(
        text = stringResource(R.string.round_guessing_model, guessingModelName(state)),
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.testTag("round_guessing_model"),
    )
    if (!state.isAllYouCanDraw) {
        Text(
            stringResource(
                R.string.banked_progress,
                state.currentPlayerResults.count { it.outcome == RoundOutcome.RECOGNIZED },
                state.currentPlayerScore,
            ),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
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

@Composable
private fun guessingModelName(state: GameState): String =
    stringResource(
        when {
            state.isLoading -> R.string.model_loading
            state.isDemo -> R.string.model_demo
            else -> R.string.vitamin_name
        },
    )

@Composable
private fun DrawingPrompt(state: GameState, promptMaxLines: Int) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Column(Modifier.weight(1f)) {
            Text(
                stringResource(
                    if (state.phase == GamePhase.WaitingToDraw) {
                        R.string.prompt_hidden_label
                    } else {
                        R.string.draw_label
                    },
                ),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary,
            )
            if (state.phase == GamePhase.WaitingToDraw) {
                HiddenPrompt()
            } else {
                Text(
                    text = doodleName(state.target),
                    style = MaterialTheme.typography.headlineLarge.syllableBreaks(),
                    maxLines = promptMaxLines,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.testTag("target"),
                )
            }
        }
        // A mustard sticker in both themes: the clock is the one thing to find at a glance.
        Surface(
            modifier = Modifier.rotate(TIMER_TILT_DEGREES).testTag("fullscreen_time"),
            color = Senf,
            contentColor = Ink,
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(2.dp, Ink),
        ) {
            // A fixed minimum width keeps the prompt from shifting as the digits count down.
            Text(
                text = timeText(state.roundTimeLeftMs),
                modifier = Modifier.widthIn(min = 96.dp).padding(12.dp).testTag("timer"),
                style = MaterialTheme.typography.titleLarge.copy(fontFeatureSettings = "tnum"),
                textAlign = TextAlign.Center,
            )
        }
    }
}

// The covered prompt: a scribbled-over ink bar with a question-mark sticker, so it reads as
// "secret word" at a glance. Screen readers still hear the explanation.
@Composable
private fun HiddenPrompt() {
    val description = stringResource(R.string.prompt_hidden)
    val shape = RoundedCornerShape(10.dp)
    Box(
        Modifier.padding(top = 4.dp)
            .widthIn(max = 260.dp)
            .fillMaxWidth(HIDDEN_PROMPT_WIDTH)
            .height(40.dp)
            .clip(shape)
            .background(Ink)
            .clearAndSetSemantics {
                contentDescription = description
                testTag = "target"
            },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.matchParentSize()) {
            // Pencil scribbles across the bar, like a word crossed out on paper.
            val scribble =
                Path().apply {
                    moveTo(x = size.width * SCRIBBLE_MARGIN, y = size.height * .7f)
                    var x = size.width * SCRIBBLE_MARGIN
                    var isUp = true
                    while (x < size.width * (1 - SCRIBBLE_MARGIN)) {
                        x += size.height * SCRIBBLE_STEP
                        lineTo(x = x, y = size.height * if (isUp) .3f else .7f)
                        isUp = !isUp
                    }
                }
            drawPath(
                scribble,
                Himmelblau,
                style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
            )
        }
        Surface(
            modifier = Modifier.rotate(QUESTION_TILT_DEGREES),
            shape = CircleShape,
            color = Senf,
            contentColor = Ink,
            border = BorderStroke(2.dp, Ink),
        ) {
            Text(
                text = "?",
                modifier = Modifier.padding(horizontal = 12.dp),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
            )
        }
    }
}
