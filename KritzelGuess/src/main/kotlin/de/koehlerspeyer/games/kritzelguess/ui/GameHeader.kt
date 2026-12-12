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
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Star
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
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import de.koehlerspeyer.games.kritzelguess.R
import de.koehlerspeyer.games.kritzelguess.game.GamePhase
import de.koehlerspeyer.games.kritzelguess.game.GameState
import de.koehlerspeyer.games.kritzelguess.ml.DrawingDifficulty
import de.koehlerspeyer.games.kritzelguess.ui.theme.Himmelblau
import de.koehlerspeyer.games.kritzelguess.ui.theme.Ink
import de.koehlerspeyer.games.kritzelguess.ui.theme.Senf

private const val TIMER_TILT_DEGREES = 2f
private const val HIDDEN_PROMPT_WIDTH = .85f
private const val QUESTION_TILT_DEGREES = -6f
private const val SCRIBBLE_MARGIN = .06f
private const val SCRIBBLE_STEP = .45f

/**
 * The drawing screen's header: who draws, which round and how hard, the points at stake, then the prompt and the clock.
 * Everything else, such as the model name or banked totals, waits for the round result.
 */
@Composable
internal fun GameHeader(state: GameState, onExit: () -> Unit, promptMaxLines: Int) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            IconButton(onClick = onExit, modifier = Modifier.size(48.dp)) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, stringResource(R.string.exit_game))
            }
            Column(Modifier.weight(1f)) {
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
            ScorePill(state)
        }
        DrawingPrompt(state, promptMaxLines)
    }
}

@Composable
private fun RoundLine(state: GameState) {
    Row(verticalAlignment = Alignment.CenterVertically) {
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
            modifier = Modifier.weight(1f, fill = false),
        )
        Text(
            text = " · ",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.clearAndSetSemantics {},
        )
        Text(
            text = modelDifficultyName(state.selectedModel),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary,
            maxLines = 1,
            modifier = Modifier.testTag("round_difficulty"),
        )
    }
}

// Points at stake, or the streak in All you can draw, as a small outlined pill that screen readers hear in full.
@Composable
private fun ScorePill(state: GameState) {
    val label =
        if (state.isAllYouCanDraw) {
            stringResource(R.string.streak_score, state.totalScore)
        } else {
            stringResource(R.string.points_label, state.remainingScore)
        }
    Surface(
        modifier =
            Modifier.clearAndSetSemantics {
                text = AnnotatedString(label)
                testTag = "fullscreen_points"
            },
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = inkBorder(1.5.dp),
    ) {
        Row(
            Modifier.padding(start = 8.dp, end = 12.dp, top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Icon(
                imageVector = if (state.isAllYouCanDraw) Icons.Rounded.CheckCircle else Icons.Rounded.Star,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
                tint = MaterialTheme.colorScheme.primary,
            )
            Text(
                if (state.isAllYouCanDraw) state.totalScore.toString() else label,
                style = MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = "tnum"),
                maxLines = 1,
            )
        }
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
